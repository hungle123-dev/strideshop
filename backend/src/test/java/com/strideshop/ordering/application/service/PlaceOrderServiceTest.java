package com.strideshop.ordering.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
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
import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.springframework.dao.OptimisticLockingFailureException;

import com.strideshop.cart.application.port.driving.RemovePurchasedItemsUseCase;
import com.strideshop.common.application.dto.MoneyView;
import com.strideshop.common.domain.event.DomainEvent;
import com.strideshop.common.domain.event.DomainEventPublisher;
import com.strideshop.common.domain.model.Email;
import com.strideshop.common.domain.model.Money;
import com.strideshop.common.domain.util.SecretTokens;
import com.strideshop.inventory.application.dto.ReservationView;
import com.strideshop.inventory.application.dto.ReserveStockCommand;
import com.strideshop.inventory.application.port.driving.CommitReservationUseCase;
import com.strideshop.inventory.application.port.driving.LockStockUseCase;
import com.strideshop.inventory.application.port.driving.ReserveStockUseCase;
import com.strideshop.inventory.domain.exception.StockShortageException;
import com.strideshop.ordering.application.dto.CheckoutLineView;
import com.strideshop.ordering.application.dto.CheckoutQuoteView;
import com.strideshop.ordering.application.dto.PlaceOrderCommand;
import com.strideshop.ordering.application.dto.PlacedOrderView;
import com.strideshop.ordering.application.dto.QuoteCheckoutCommand;
import com.strideshop.ordering.application.port.driven.OrderNumberPort;
import com.strideshop.ordering.application.port.driven.OrderRepositoryPort;
import com.strideshop.ordering.application.port.driven.PlacedOrderReceiptPort;
import com.strideshop.ordering.application.port.driving.QuoteCheckoutUseCase;
import com.strideshop.ordering.domain.event.OrderPlacedEvent;
import com.strideshop.ordering.domain.exception.CartChangedException;
import com.strideshop.ordering.domain.exception.CartEmptyException;
import com.strideshop.ordering.domain.exception.PriceChangedException;
import com.strideshop.ordering.domain.model.Order;
import com.strideshop.ordering.domain.model.OrderLine;
import com.strideshop.ordering.domain.model.OrderNumber;
import com.strideshop.ordering.domain.model.OrderStatus;
import com.strideshop.ordering.domain.model.PaymentMethod;
import com.strideshop.ordering.domain.model.ShippingAddress;
import com.strideshop.ordering.domain.model.ShippingMethod;
import com.strideshop.payment.application.dto.OpenPaymentCommand;
import com.strideshop.payment.application.port.driving.OpenPaymentUseCase;

/**
 * ORD-03, ORD-05, ORD-07, REV-07: what placing an order must do, independent of how its steps are
 * arranged. The database side (rollback, no oversell, two tabs on one cart) is in {@code
 * PlaceOrderIT} and {@code CheckoutConcurrencyIT}.
 */
class PlaceOrderServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-11T10:00:00Z");
    private static final Instant EXPIRES = NOW.plusSeconds(15 * 60);
    private static final UUID CART = UUID.randomUUID();
    private static final long CART_VERSION = 5;
    private static final UUID SKU = UUID.randomUUID();
    private static final OrderNumber NUMBER = OrderNumber.of(2026, 1);

    private QuoteCheckoutUseCase quoteCheckout;
    private OrderNumberPort orderNumbers;
    private ReserveStockUseCase reserveStock;
    private CommitReservationUseCase commitReservation;
    private LockStockUseCase lockStock;
    private OrderRepositoryPort orders;
    private RemovePurchasedItemsUseCase purchasedItems;
    private OpenPaymentUseCase openPayment;
    private DomainEventPublisher events;
    private PlacedOrderReceiptPort receipts;
    private PlaceOrderService service;

    @BeforeEach
    void setUp() {
        quoteCheckout = mock(QuoteCheckoutUseCase.class);
        orderNumbers = mock(OrderNumberPort.class);
        reserveStock = mock(ReserveStockUseCase.class);
        commitReservation = mock(CommitReservationUseCase.class);
        lockStock = mock(LockStockUseCase.class);
        orders = mock(OrderRepositoryPort.class);
        purchasedItems = mock(RemovePurchasedItemsUseCase.class);
        openPayment = mock(OpenPaymentUseCase.class);
        events = mock(DomainEventPublisher.class);
        receipts = mock(PlacedOrderReceiptPort.class);
        service =
                new PlaceOrderService(
                        quoteCheckout,
                        orderNumbers,
                        reserveStock,
                        commitReservation,
                        lockStock,
                        orders,
                        purchasedItems,
                        openPayment,
                        events,
                        receipts,
                        Clock.fixed(NOW, ZoneOffset.UTC));
        when(quoteCheckout.quote(new QuoteCheckoutCommand(null, CART, ShippingMethod.STANDARD)))
                .thenReturn(quote());
        when(orderNumbers.next()).thenReturn(NUMBER);
        when(reserveStock.reserve(any()))
                .thenReturn(new ReservationView(UUID.randomUUID(), EXPIRES));
        when(orders.save(any())).thenAnswer(call -> call.getArgument(0));
    }

    /** TD-14: the answer for a resend is stored by the same transaction that stores the order. */
    @Test
    void keepsTheAnswer_forAResend() {
        PlacedOrderView placed = service.place(command(PaymentMethod.CARD));

        verify(receipts).keep(placed);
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
        verify(lockStock).lock(List.of(SKU));
        verifyNoInteractions(openPayment);
        // Q-2: the bought units leave the cart in this transaction, checked against the version
        // the customer was quoted.
        verify(purchasedItems).remove(CART, CART_VERSION, Map.of(SKU, 2));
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
    void everyGuestOrder_getsAnAccessToken_thatOnlyItsHashOpens() {
        PlacedOrderView placed = service.place(command(PaymentMethod.COD));

        Order order = savedOrder();
        assertThat(placed.accessToken()).hasSize(43).matches("[A-Za-z0-9_-]+");
        assertThat(order.getAccessTokenHash())
                .isEqualTo(SecretTokens.hash(placed.accessToken()))
                .isNotEqualTo(placed.accessToken());
        assertThat(order.isViewableWith(SecretTokens.hash(placed.accessToken()), NOW)).isTrue();
        assertThat(placed.toString()).doesNotContain(placed.accessToken());
    }

    /** ORD-08: opened by signing in. A cookie would still open it after signing out. */
    @Test
    void customersOrder_belongsToTheAccount_andHasNoAccessToken() {
        UUID lan = UUID.randomUUID();
        when(quoteCheckout.quote(new QuoteCheckoutCommand(lan, CART, ShippingMethod.STANDARD)))
                .thenReturn(quote());

        PlacedOrderView placed = service.place(command(lan, PaymentMethod.COD));

        assertThat(savedOrder().isPlacedBy(lan)).isTrue();
        assertThat(savedOrder().getAccessTokenHash()).isNull();
        assertThat(placed.accessToken()).isNull();
    }

    /** BD-12: the customer agreed to 1,830,000 ₫; a price rose meanwhile. Nothing happens. */
    @Test
    void totalOtherThanTheOneSeen_placesNothing_andTellsBothTotals() {
        PlaceOrderCommand stale = command(null, PaymentMethod.COD, vndMoney(1_800_000));

        assertThatThrownBy(() -> service.place(stale))
                .isInstanceOfSatisfying(
                        PriceChangedException.class,
                        e -> {
                            assertThat(e.getCode()).isEqualTo("PRICE_CHANGED");
                            assertThat(e.getExpectedTotal()).isEqualTo(vndMoney(1_800_000));
                            assertThat(e.getTotal()).isEqualTo(vndMoney(1_830_000));
                        });
        verifyNoInteractions(
                orderNumbers,
                lockStock,
                purchasedItems,
                reserveStock,
                orders,
                commitReservation,
                openPayment,
                events);
    }

    /** Same number in another currency is another price. */
    @Test
    void sameAmountInAnotherCurrency_isAChangedPrice() {
        PlaceOrderCommand usd =
                command(
                        null,
                        PaymentMethod.COD,
                        Money.ofMinor(1_830_000, Currency.getInstance("USD")));

        assertThatThrownBy(() -> service.place(usd)).isInstanceOf(PriceChangedException.class);
        verifyNoInteractions(reserveStock, orders);
    }

    @Test
    void twoOrders_getDifferentTokens() {
        String first = service.place(command(PaymentMethod.COD)).accessToken();
        String second = service.place(command(PaymentMethod.COD)).accessToken();

        assertThat(first).isNotEqualTo(second);
    }

    @Test
    void card_holdsStock_takesItemsOutOfTheCart_andWaitsForPaymentUntilTheHoldExpires() {
        // No provider call here (G4.06): only the payment row, in this transaction; the attempt
        // is created by StartPaymentAttemptService after it commits.
        PlacedOrderView placed = service.place(command(PaymentMethod.CARD));

        Order order = savedOrder();
        assertThat(order.getStatus()).isEqualTo(OrderStatus.PENDING_PAYMENT);
        verify(reserveStock).reserve(any());
        verify(commitReservation, never()).commit(any());
        // Q-1: an order is a decision, however it is paid; the unpaid order is in the account.
        verify(purchasedItems).remove(CART, CART_VERSION, Map.of(SKU, 2));
        verify(openPayment)
                .open(
                        new OpenPaymentCommand(
                                order.getId(), "SS-2026-000001", order.getCharges().total()));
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
        verifyNoInteractions(
                reserveStock, commitReservation, orders, purchasedItems, openPayment, events);
    }

    /**
     * ORD-12: the order number locks the year's counter row until commit. Taking it before the
     * stock rows would let two checkouts wait for each other (one holds the counter and wants a
     * stock row, the other holds that stock row and wants the counter).
     */
    @Test
    void stockRowsAreLocked_beforeTheOrderNumberIsTaken() {
        service.place(command(PaymentMethod.COD));

        InOrder inOrder = inOrder(lockStock, orderNumbers, reserveStock);
        inOrder.verify(lockStock).lock(List.of(SKU));
        inOrder.verify(orderNumbers).next();
        inOrder.verify(reserveStock).reserve(any());
    }

    /**
     * REV-07 U-1: tab B quoted size 42; tab A swapped it for 43 1/3 at the same price. The total
     * still matches, so only the cart version tells: nothing is placed, held or taken.
     */
    @Test
    void cartChangedSinceTheQuoteTheCustomerSaw_placesNothing() {
        PlaceOrderCommand stale =
                command(null, PaymentMethod.COD, vndMoney(1_830_000), CART_VERSION - 1);

        assertThatThrownBy(() -> service.place(stale))
                .isInstanceOfSatisfying(
                        CartChangedException.class,
                        e -> assertThat(e.getCode()).isEqualTo("CART_CHANGED"));
        verifyNoInteractions(
                orderNumbers,
                lockStock,
                reserveStock,
                orders,
                purchasedItems,
                commitReservation,
                openPayment,
                events,
                receipts);
    }

    /**
     * The other tab changed the cart, or ordered it, after this transaction read it: the cart's
     * optimistic lock fails. Same answer as above, and the whole order rolls back with it.
     */
    @Test
    void cartChangedWhileOrdering_isCartChanged_andNothingIsAnnouncedOrKept() {
        doThrow(new OptimisticLockingFailureException("cart changed"))
                .when(purchasedItems)
                .remove(CART, CART_VERSION, Map.of(SKU, 2));

        assertThatThrownBy(() -> service.place(command(PaymentMethod.COD)))
                .isInstanceOf(CartChangedException.class);
        verifyNoInteractions(commitReservation, events, receipts);
    }

    /** Every path that touches stock and cart locks stock first and the cart row last. */
    @Test
    void itemsLeaveTheCart_afterTheOrderIsSaved_andTheCartRowIsLockedLast() {
        service.place(command(PaymentMethod.COD));

        InOrder inOrder = inOrder(lockStock, reserveStock, orders, purchasedItems, events);
        inOrder.verify(lockStock).lock(List.of(SKU));
        inOrder.verify(reserveStock).reserve(any());
        inOrder.verify(orders).save(any());
        inOrder.verify(purchasedItems).remove(CART, CART_VERSION, Map.of(SKU, 2));
        inOrder.verify(events).publishAll(any());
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
        return command(null, paymentMethod);
    }

    private static PlaceOrderCommand command(UUID customerId, PaymentMethod paymentMethod) {
        return command(customerId, paymentMethod, vndMoney(1_830_000));
    }

    private static PlaceOrderCommand command(
            UUID customerId, PaymentMethod paymentMethod, Money expectedTotal) {
        return command(customerId, paymentMethod, expectedTotal, CART_VERSION);
    }

    private static PlaceOrderCommand command(
            UUID customerId,
            PaymentMethod paymentMethod,
            Money expectedTotal,
            long expectedCartVersion) {
        return new PlaceOrderCommand(
                customerId,
                CART,
                new Email("guest@example.com"),
                new ShippingAddress(
                        "Nguyen Van A", "0900000000", "1 Duong ABC", null, null, null, "Ha Noi"),
                ShippingMethod.STANDARD,
                paymentMethod,
                expectedTotal,
                expectedCartVersion);
    }

    private static Money vndMoney(long amount) {
        return Money.ofMinor(amount, Currency.getInstance("VND"));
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
                vnd(1_830_000),
                CART_VERSION);
    }

    private static MoneyView vnd(long amount) {
        return new MoneyView(amount, "VND");
    }
}
