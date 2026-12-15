package com.strideshop.ordering.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.Currency;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.strideshop.common.domain.model.Email;
import com.strideshop.common.domain.model.Money;
import com.strideshop.ordering.application.dto.PlaceOrderCommand;
import com.strideshop.ordering.application.dto.PlacedOrderView;
import com.strideshop.ordering.application.port.driven.OrderRepositoryPort;
import com.strideshop.ordering.domain.exception.PreviousOrderPaidException;
import com.strideshop.ordering.domain.exception.PreviousOrderPaymentPendingException;
import com.strideshop.ordering.domain.model.Order;
import com.strideshop.ordering.domain.model.OrderNumber;
import com.strideshop.ordering.domain.model.OrderStatus;
import com.strideshop.ordering.domain.model.PaymentMethod;
import com.strideshop.ordering.domain.model.ShippingAddress;
import com.strideshop.ordering.domain.model.ShippingMethod;
import com.strideshop.payment.application.dto.PaymentSettlement;
import com.strideshop.payment.application.port.driving.SettlePaymentUseCase;

/**
 * ORD-07, BD-09: before placing, every pending order of the same cart must be unable to take money.
 * What happens inside the transaction is in {@link OrderPlacerTest}.
 */
class PlaceOrderServiceTest {

    private static final UUID CART = UUID.fromString("c0000000-0000-4000-8000-000000000021");

    private OrderRepositoryPort orders;
    private SettlePaymentUseCase settlePayment;
    private OrderPlacer placer;
    private PlaceOrderService service;
    private final PlacedOrderView placed =
            new PlacedOrderView("SS-2026-000022", OrderStatus.CONFIRMED_COD, null, null, "token");

    @BeforeEach
    void setUp() {
        orders = mock(OrderRepositoryPort.class);
        settlePayment = mock(SettlePaymentUseCase.class);
        placer = mock(OrderPlacer.class);
        service = new PlaceOrderService(orders, settlePayment, placer);
        when(orders.findPendingByCartId(CART)).thenReturn(List.of());
        when(placer.place(any(), any())).thenReturn(placed);
    }

    @Test
    void noPreviousOrder_placesStraightAway() {
        PlaceOrderCommand command = command(CART);

        assertThat(service.place(command)).isSameAs(placed);
        verify(placer).place(command, List.of());
        verifyNoInteractions(settlePayment);
    }

    @Test
    void noCart_doesNotLookForPreviousOrders() {
        PlaceOrderCommand command = command(null);

        service.place(command);

        verifyNoInteractions(orders, settlePayment);
        verify(placer).place(command, List.of());
    }

    @Test
    void previousOrdersThatCanNoLongerBePaid_areSupersededByTheNewOne() {
        Order first = pending(1);
        Order second = pending(2);
        when(orders.findPendingByCartId(CART)).thenReturn(List.of(first, second));
        when(settlePayment.settle(first.getId())).thenReturn(PaymentSettlement.CLOSABLE);
        when(settlePayment.settle(second.getId())).thenReturn(PaymentSettlement.CLOSABLE);
        PlaceOrderCommand command = command(CART);

        service.place(command);

        verify(placer).place(command, List.of(first.getId(), second.getId()));
    }

    @Test
    void previousOrderJustPaid_isAConflict_andNothingIsPlaced() {
        Order previous = pending(1);
        when(orders.findPendingByCartId(CART)).thenReturn(List.of(previous));
        when(settlePayment.settle(previous.getId())).thenReturn(PaymentSettlement.PAID);

        assertThatThrownBy(() -> service.place(command(CART)))
                .isInstanceOf(PreviousOrderPaidException.class)
                .hasMessageContaining(previous.getNumber().value());
        verify(placer, never()).place(any(), any());
    }

    @Test
    void previousOrderUndecided_asksToTryAgain_andNothingIsPlaced() {
        Order previous = pending(1);
        when(orders.findPendingByCartId(CART)).thenReturn(List.of(previous));
        when(settlePayment.settle(previous.getId())).thenReturn(PaymentSettlement.UNDECIDED);

        assertThatThrownBy(() -> service.place(command(CART)))
                .isInstanceOf(PreviousOrderPaymentPendingException.class);
        verify(placer, never()).place(any(), any());
    }

    private static Order pending(int seq) {
        return Order.builder()
                .id(UUID.randomUUID())
                .number(OrderNumber.of(2026, seq))
                .cartId(CART)
                .paymentMethod(PaymentMethod.CARD)
                .placedAt(Instant.parse("2026-12-12T10:00:00Z"))
                .status(OrderStatus.PENDING_PAYMENT)
                .build();
    }

    private static PlaceOrderCommand command(UUID cartId) {
        return new PlaceOrderCommand(
                null,
                cartId,
                new Email("guest@example.com"),
                new ShippingAddress(
                        "Nguyen Van A", "0900000000", "1 Duong ABC", null, null, null, "Ha Noi"),
                ShippingMethod.STANDARD,
                PaymentMethod.COD,
                Money.ofMinor(1_830_000, Currency.getInstance("VND")));
    }
}
