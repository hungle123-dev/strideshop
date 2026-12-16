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

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.springframework.dao.OptimisticLockingFailureException;

import com.strideshop.common.domain.event.DomainEvent;
import com.strideshop.common.domain.event.DomainEventPublisher;
import com.strideshop.inventory.application.port.driving.RestockReservationUseCase;
import com.strideshop.ordering.application.dto.StaffTransition;
import com.strideshop.ordering.application.dto.TransitionOrderCommand;
import com.strideshop.ordering.application.port.driven.OrderRepositoryPort;
import com.strideshop.ordering.domain.event.OrderCancelledEvent;
import com.strideshop.ordering.domain.exception.InvalidOrderTransitionException;
import com.strideshop.ordering.domain.exception.PaymentNotSettledException;
import com.strideshop.ordering.domain.model.Order;
import com.strideshop.ordering.domain.model.OrderNumber;
import com.strideshop.ordering.domain.model.OrderStatus;
import com.strideshop.ordering.domain.model.PaymentMethod;
import com.strideshop.payment.application.port.driving.RequestRefundUseCase;

/** ORD-09, M4 plan D-8, D-9: cancel, restock and owe the refund, in that order, all or nothing. */
class OrderCancellerTest {

    private static final Instant NOW = Instant.parse("2026-12-15T09:00:00Z");
    private static final OrderNumber NUMBER = OrderNumber.of(2026, 21);
    private static final UUID ORDER = UUID.fromString("0a000000-0000-4000-8000-000000000021");
    private static final UUID BY = UUID.fromString("0b000000-0000-4000-8000-000000000021");

    private OrderRepositoryPort orders;
    private RestockReservationUseCase restock;
    private RequestRefundUseCase requestRefund;
    private DomainEventPublisher events;
    private OrderCanceller canceller;

    @BeforeEach
    void setUp() {
        orders = mock(OrderRepositoryPort.class);
        restock = mock(RestockReservationUseCase.class);
        requestRefund = mock(RequestRefundUseCase.class);
        events = mock(DomainEventPublisher.class);
        canceller = new OrderCanceller(orders, restock, requestRefund, events);
    }

    @Test
    void paidOrder_isCancelled_thenRestocked_thenOwesARefund() {
        Order order = givenOrder(OrderStatus.PAID, PaymentMethod.CARD);

        assertThat(canceller.cancelForCustomer(ORDER, NOW)).isTrue();

        assertThat(order.getStatus()).isEqualTo(OrderStatus.CANCELLED);
        assertThat(order.isRefundRequired()).isTrue();
        assertThat(order.getHistory().getLast().note()).isEqualTo("cancelled by customer");
        assertThat(order.getHistory().getLast().at()).isEqualTo(NOW);
        assertThat(order.getHistory().getLast().by()).isEqualTo(BY);
        // the order row first: a concurrent writer loses before stock or money is touched
        InOrder steps = inOrder(orders, restock, requestRefund, events);
        steps.verify(orders).save(order);
        steps.verify(restock).restock(ORDER);
        steps.verify(requestRefund).requestRefund(ORDER);
        ArgumentCaptor<List<DomainEvent>> published = eventsCaptor();
        steps.verify(events).publishAll(published.capture());
        assertThat(published.getValue())
                .singleElement()
                .isInstanceOfSatisfying(
                        OrderCancelledEvent.class,
                        e -> {
                            assertThat(e.previousStatus()).isEqualTo("PAID");
                            assertThat(e.refundRequired()).isTrue();
                        });
    }

    @Test
    void codOrder_isCancelled_andRestocked_withNoMoneyToRefund() {
        Order order = givenOrder(OrderStatus.CONFIRMED_COD, PaymentMethod.COD);

        assertThat(canceller.cancelForCustomer(ORDER, NOW)).isFalse();

        assertThat(order.getStatus()).isEqualTo(OrderStatus.CANCELLED);
        assertThat(order.isRefundRequired()).isFalse();
        verify(orders).save(order);
        verify(restock).restock(ORDER);
        verifyNoInteractions(requestRefund);
    }

    @Test
    void pendingOrder_isNotClosedHere_itsMoneyIsNotSettled() {
        Order order = givenOrder(OrderStatus.PENDING_PAYMENT, PaymentMethod.CARD);

        assertThatThrownBy(() -> canceller.cancelForCustomer(ORDER, NOW))
                .isInstanceOf(PaymentNotSettledException.class)
                .hasFieldOrPropertyWithValue("code", "PAYMENT_NOT_SETTLED")
                .hasMessageContaining(NUMBER.value());
        assertThat(order.getStatus()).isEqualTo(OrderStatus.PENDING_PAYMENT);
        assertNothingWritten();
    }

    @ParameterizedTest
    @EnumSource(
            value = OrderStatus.class,
            names = {
                "PROCESSING",
                "SHIPPED",
                "DELIVERED",
                "RETURN_REQUESTED",
                "RETURNED",
                "CANCELLED",
                "EXPIRED"
            })
    void orderPastThePointOfCancelling_isRefused_beforeAnythingIsWritten(OrderStatus status) {
        givenOrder(status, PaymentMethod.CARD);

        assertThatThrownBy(() -> canceller.cancelForCustomer(ORDER, NOW))
                .isInstanceOf(InvalidOrderTransitionException.class)
                .hasFieldOrPropertyWithValue("code", "ORDER_INVALID_TRANSITION");
        assertNothingWritten();
    }

    /** ORD-10: staff may cancel what the customer may not, the same way: order, stock, money. */
    @ParameterizedTest
    @EnumSource(
            value = OrderStatus.class,
            names = {"PROCESSING", "SHIPPED"})
    void staffCancelsAnOrderInTheWarehouseOrBack_restocks_andOwesTheRefund(OrderStatus status) {
        Order order = givenOrder(status, PaymentMethod.CARD);
        UUID staff = UUID.randomUUID();

        assertThat(canceller.cancelForStaff(ORDER, staffCancel(status, staff), NOW)).isTrue();

        assertThat(order.getStatus()).isEqualTo(OrderStatus.CANCELLED);
        assertThat(order.getHistory().getLast().note()).isEqualTo("parcel back");
        assertThat(order.getHistory().getLast().by()).isEqualTo(staff);
        InOrder steps = inOrder(orders, restock, requestRefund, events);
        steps.verify(orders).save(order);
        steps.verify(restock).restock(ORDER);
        steps.verify(requestRefund).requestRefund(ORDER);
        steps.verify(events).publishAll(any());
    }

    /** WEB-16: seen while packing, shipped since: the units are on a truck, not back in stock. */
    @Test
    void orderMovedOnSinceStaffLooked_isRefused_andNothingIsWritten() {
        givenOrder(OrderStatus.SHIPPED, PaymentMethod.CARD);
        TransitionOrderCommand outdated = staffCancel(OrderStatus.PROCESSING, UUID.randomUUID());

        assertThatThrownBy(() -> canceller.cancelForStaff(ORDER, outdated, NOW))
                .isInstanceOf(OptimisticLockingFailureException.class);
        assertNothingWritten();
    }

    private static TransitionOrderCommand staffCancel(OrderStatus seen, UUID staff) {
        return new TransitionOrderCommand(
                "SS-2026-000001", seen, StaffTransition.CANCELLED, null, "parcel back", staff);
    }

    @Test
    void staffCannotCancelADeliveredOrder() {
        givenOrder(OrderStatus.DELIVERED, PaymentMethod.CARD);

        assertThatThrownBy(
                        () ->
                                canceller.cancelForStaff(
                                        ORDER,
                                        staffCancel(OrderStatus.DELIVERED, UUID.randomUUID()),
                                        NOW))
                .isInstanceOf(InvalidOrderTransitionException.class);
        assertNothingWritten();
    }

    @Test
    void lostTheRaceOnTheOrderRow_touchesNeitherStockNorMoney() {
        givenOrder(OrderStatus.PAID, PaymentMethod.CARD);
        when(orders.save(any())).thenThrow(new OptimisticLockingFailureException("version"));

        assertThatThrownBy(() -> canceller.cancelForCustomer(ORDER, NOW))
                .isInstanceOf(OptimisticLockingFailureException.class);
        verifyNoInteractions(restock, requestRefund, events);
    }

    @Test
    void restockFails_propagates_soTheWholeCancellationRollsBack() {
        givenOrder(OrderStatus.PAID, PaymentMethod.CARD);
        doThrow(new IllegalStateException("No reservation")).when(restock).restock(ORDER);

        assertThatThrownBy(() -> canceller.cancelForCustomer(ORDER, NOW))
                .isInstanceOf(IllegalStateException.class);
        verifyNoInteractions(requestRefund, events);
    }

    @Test
    void unknownOrder_isAProgrammingError() {
        when(orders.findById(ORDER)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> canceller.cancelForCustomer(ORDER, NOW))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining(ORDER.toString());
    }

    private void assertNothingWritten() {
        verify(orders, never()).save(any());
        verifyNoInteractions(restock, requestRefund, events);
    }

    @SuppressWarnings("unchecked")
    private static ArgumentCaptor<List<DomainEvent>> eventsCaptor() {
        return ArgumentCaptor.forClass(List.class);
    }

    private Order givenOrder(OrderStatus status, PaymentMethod method) {
        Order order =
                Order.builder()
                        .id(ORDER)
                        .number(NUMBER)
                        .customerId(BY)
                        .paymentMethod(method)
                        .paymentRef(
                                method == PaymentMethod.CARD
                                                && status != OrderStatus.PENDING_PAYMENT
                                        ? "pi_21"
                                        : null)
                        .placedAt(NOW.minusSeconds(3600))
                        .status(status)
                        .build();
        when(orders.findById(ORDER)).thenReturn(Optional.of(order));
        return order;
    }
}
