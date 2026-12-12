package com.strideshop.ordering.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Currency;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import com.strideshop.common.application.dto.MoneyView;
import com.strideshop.common.domain.event.DomainEvent;
import com.strideshop.common.domain.event.DomainEventPublisher;
import com.strideshop.common.domain.model.Email;
import com.strideshop.common.domain.model.Money;
import com.strideshop.inventory.application.dto.ReservationView;
import com.strideshop.inventory.application.dto.ReserveStockCommand;
import com.strideshop.inventory.application.port.driving.CommitReservationUseCase;
import com.strideshop.inventory.application.port.driving.ReserveStockUseCase;
import com.strideshop.inventory.domain.exception.StockShortageException;
import com.strideshop.ordering.application.dto.CheckoutLineView;
import com.strideshop.ordering.application.dto.CheckoutQuoteView;
import com.strideshop.ordering.application.dto.PlaceOrderCommand;
import com.strideshop.ordering.application.dto.PlacedOrderView;
import com.strideshop.ordering.application.dto.QuoteCheckoutCommand;
import com.strideshop.ordering.application.port.driven.OrderNumberPort;
import com.strideshop.ordering.application.port.driven.OrderRepositoryPort;
import com.strideshop.ordering.application.port.driving.QuoteCheckoutUseCase;
import com.strideshop.ordering.domain.event.OrderPlacedEvent;
import com.strideshop.ordering.domain.exception.CartEmptyException;
import com.strideshop.ordering.domain.model.Order;
import com.strideshop.ordering.domain.model.OrderLine;
import com.strideshop.ordering.domain.model.OrderNumber;
import com.strideshop.ordering.domain.model.OrderStatus;
import com.strideshop.ordering.domain.model.PaymentMethod;
import com.strideshop.ordering.domain.model.ShippingAddress;
import com.strideshop.ordering.domain.model.ShippingMethod;

/**
 * ORD-03, ORD-05: what {@code PlaceOrderService} must do, independent of how its steps are
 * arranged. The database side (rollback, no oversell) is in {@code PlaceOrderIT} and {@code
 * CheckoutConcurrencyIT}.
 */
class PlaceOrderServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-11T10:00:00Z");
    private static final Instant EXPIRES = NOW.plusSeconds(15 * 60);
    private static final UUID CART = UUID.randomUUID();
    private static final UUID SKU = UUID.randomUUID();
    private static final OrderNumber NUMBER = OrderNumber.of(2026, 1);

    private QuoteCheckoutUseCase quoteCheckout;
    private OrderNumberPort orderNumbers;
    private ReserveStockUseCase reserveStock;
    private CommitReservationUseCase commitReservation;
    private OrderRepositoryPort orders;
    private DomainEventPublisher events;
    private PlaceOrderService service;

    @BeforeEach
    void setUp() {
        quoteCheckout = mock(QuoteCheckoutUseCase.class);
        orderNumbers = mock(OrderNumberPort.class);
        reserveStock = mock(ReserveStockUseCase.class);
        commitReservation = mock(CommitReservationUseCase.class);
        orders = mock(OrderRepositoryPort.class);
        events = mock(DomainEventPublisher.class);
        service =
                new PlaceOrderService(
                        quoteCheckout,
                        orderNumbers,
                        reserveStock,
                        commitReservation,
                        orders,
                        events,
                        Clock.fixed(NOW, ZoneOffset.UTC));
        when(quoteCheckout.quote(new QuoteCheckoutCommand(CART, ShippingMethod.STANDARD)))
                .thenReturn(quote());
        when(orderNumbers.next()).thenReturn(NUMBER);
        when(reserveStock.reserve(any()))
                .thenReturn(new ReservationView(UUID.randomUUID(), EXPIRES));
        when(orders.save(any())).thenAnswer(call -> call.getArgument(0));
    }

    @Test
    void cod_holdsThenCommitsStock_announcesThePlacedOrder_andIsConfirmed() {
        PlacedOrderView placed = service.place(command(PaymentMethod.COD));

        Order order = savedOrder();
        assertThat(order.getStatus()).isEqualTo(OrderStatus.CONFIRMED_COD);
        assertThat(order.getNumber()).isEqualTo(NUMBER);
        assertThat(order.getPlacedAt()).isEqualTo(NOW);
        assertThat(order.getEmail()).isEqualTo(new Email("guest@example.com"));
        assertThat(order.getLines())
                .containsExactly(
                        new OrderLine(
                                SKU,
                                "Evo Runner",
                                "Midnight Black",
                                "42",
                                "https://cdn.example/EVO1/1.webp",
                                Money.ofMinor(900_000, Currency.getInstance("VND")),
                                2));
        assertThat(order.getCharges().shippingFee().amountMinor()).isEqualTo(30_000);
        assertThat(order.getCharges().total().amountMinor()).isEqualTo(1_830_000);

        ArgumentCaptor<ReserveStockCommand> held =
                ArgumentCaptor.forClass(ReserveStockCommand.class);
        verify(reserveStock).reserve(held.capture());
        assertThat(held.getValue().orderId()).isEqualTo(order.getId());
        assertThat(held.getValue().lines()).containsExactly(new ReserveStockCommand.Line(SKU, 2));
        verify(commitReservation).commit(order.getId());
        // The cart is emptied after commit by OrderEventsListener (TD-10), not in this transaction.
        assertThat(published())
                .singleElement()
                .isInstanceOfSatisfying(
                        OrderPlacedEvent.class,
                        event -> {
                            assertThat(event.orderId()).isEqualTo(order.getId());
                            assertThat(event.cartId()).isEqualTo(CART);
                            assertThat(event.isCashOnDelivery()).isTrue();
                        });
        assertThat(order.getCartId()).isEqualTo(CART);

        assertThat(placed)
                .isEqualTo(
                        new PlacedOrderView(
                                "SS-2026-000001",
                                OrderStatus.CONFIRMED_COD,
                                new MoneyView(1_830_000, "VND"),
                                null,
                                placed.accessToken()));
    }

    @Test
    void everyOrder_getsAnAccessToken_thatOnlyItsHashOpens() {
        PlacedOrderView placed = service.place(command(PaymentMethod.COD));

        Order order = savedOrder();
        assertThat(placed.accessToken()).hasSize(43).matches("[A-Za-z0-9_-]+");
        assertThat(order.getAccessTokenHash())
                .isEqualTo(OrderAccessTokens.hash(placed.accessToken()))
                .isNotEqualTo(placed.accessToken());
        assertThat(order.isViewableWith(OrderAccessTokens.hash(placed.accessToken()), NOW))
                .isTrue();
        assertThat(placed.toString()).doesNotContain(placed.accessToken());
    }

    @Test
    void twoOrders_getDifferentTokens() {
        String first = service.place(command(PaymentMethod.COD)).accessToken();
        String second = service.place(command(PaymentMethod.COD)).accessToken();

        assertThat(first).isNotEqualTo(second);
    }

    @Test
    void card_holdsStock_keepsCart_andWaitsForPaymentUntilTheHoldExpires() {
        // No gateway here (G4.06): StartCardPaymentService creates the PaymentIntent after this
        // transaction commits.
        PlacedOrderView placed = service.place(command(PaymentMethod.CARD));

        Order order = savedOrder();
        assertThat(order.getStatus()).isEqualTo(OrderStatus.PENDING_PAYMENT);
        verify(reserveStock).reserve(any());
        verify(commitReservation, never()).commit(any());
        assertThat(published())
                .singleElement()
                .isInstanceOfSatisfying(
                        OrderPlacedEvent.class,
                        event -> assertThat(event.isCashOnDelivery()).isFalse());
        assertThat(placed.status()).isEqualTo(OrderStatus.PENDING_PAYMENT);
        assertThat(placed.reservationExpiresAt()).isEqualTo(EXPIRES);
    }

    @Test
    void shortStock_propagates_andNothingIsCommittedOrAnnounced() {
        when(reserveStock.reserve(any()))
                .thenThrow(
                        new StockShortageException(
                                List.of(new StockShortageException.Shortage(SKU, 2, 1))));

        assertThatThrownBy(() -> service.place(command(PaymentMethod.COD)))
                .isInstanceOf(StockShortageException.class);
        verify(commitReservation, never()).commit(any());
        verifyNoInteractions(events);
    }

    @Test
    void emptyCart_propagates_beforeAnyStockIsTouched() {
        when(quoteCheckout.quote(any())).thenThrow(new CartEmptyException());

        assertThatThrownBy(() -> service.place(command(PaymentMethod.COD)))
                .isInstanceOf(CartEmptyException.class);
        verifyNoInteractions(reserveStock, commitReservation, orders, events);
    }

    @SuppressWarnings("unchecked")
    private List<DomainEvent> published() {
        ArgumentCaptor<List<DomainEvent>> captor = ArgumentCaptor.forClass(List.class);
        verify(events).publishAll(captor.capture());
        return captor.getValue();
    }

    private Order savedOrder() {
        ArgumentCaptor<Order> saved = ArgumentCaptor.forClass(Order.class);
        verify(orders).save(saved.capture());
        return saved.getValue();
    }

    private static PlaceOrderCommand command(PaymentMethod paymentMethod) {
        return new PlaceOrderCommand(
                CART,
                new Email("guest@example.com"),
                new ShippingAddress(
                        "Nguyen Van A", "0900000000", "1 Duong ABC", null, null, null, "Ha Noi"),
                ShippingMethod.STANDARD,
                paymentMethod);
    }

    private static CheckoutQuoteView quote() {
        CheckoutLineView line =
                CheckoutLineView.builder()
                        .skuId(SKU)
                        .productName("Evo Runner")
                        .colorName("Midnight Black")
                        .sizeLabel("42")
                        .imageUrl("https://cdn.example/EVO1/1.webp")
                        .unitPrice(vnd(900_000))
                        .quantity(2)
                        .lineTotal(vnd(1_800_000))
                        .build();
        return new CheckoutQuoteView(
                List.of(line),
                ShippingMethod.STANDARD,
                vnd(1_800_000),
                vnd(0),
                vnd(30_000),
                vnd(1_830_000));
    }

    private static MoneyView vnd(long amount) {
        return new MoneyView(amount, "VND");
    }
}
