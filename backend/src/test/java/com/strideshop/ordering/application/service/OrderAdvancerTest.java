package com.strideshop.ordering.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;

import com.strideshop.common.domain.event.DomainEvent;
import com.strideshop.common.domain.event.DomainEventPublisher;
import com.strideshop.ordering.application.dto.StaffTransition;
import com.strideshop.ordering.application.dto.TransitionOrderCommand;
import com.strideshop.ordering.application.port.driven.OrderRepositoryPort;
import com.strideshop.ordering.domain.event.OrderDeliveredEvent;
import com.strideshop.ordering.domain.exception.InvalidOrderTransitionException;
import com.strideshop.ordering.domain.model.Order;
import com.strideshop.ordering.domain.model.OrderNumber;
import com.strideshop.ordering.domain.model.OrderStatus;
import com.strideshop.ordering.domain.model.PaymentMethod;
import com.strideshop.ordering.domain.model.StatusChange;

/** ORD-10: one shipping step per call, read and written in the same transaction. */
class OrderAdvancerTest {

    private static final Instant NOW = Instant.parse("2026-12-16T09:00:00Z");
    private static final OrderNumber NUMBER = OrderNumber.of(2026, 32);
    private static final UUID ORDER = UUID.fromString("0a000000-0000-4000-8000-000000000032");
    private static final UUID STAFF = UUID.fromString("5a000000-0000-4000-8000-000000000032");

    private OrderRepositoryPort orders;
    private DomainEventPublisher events;
    private OrderAdvancer advancer;

    @BeforeEach
    void setUp() {
        orders = mock(OrderRepositoryPort.class);
        events = mock(DomainEventPublisher.class);
        advancer = new OrderAdvancer(orders, events);
    }

    @Test
    void paidOrder_goesToTheWarehouse_byThatStaff() {
        Order order = givenOrder(OrderStatus.PAID);

        advancer.advance(ORDER, command(StaffTransition.PROCESSING, null), NOW);

        assertThat(order.getStatus()).isEqualTo(OrderStatus.PROCESSING);
        assertThat(order.getHistory().getLast())
                .isEqualTo(
                        new StatusChange(
                                OrderStatus.PAID, OrderStatus.PROCESSING, NOW, "picking", STAFF));
        verify(orders).save(order);
    }

    @Test
    void packedOrder_ships_withItsTrackingNumber() {
        Order order = givenOrder(OrderStatus.PROCESSING);

        advancer.advance(ORDER, command(StaffTransition.SHIPPED, " VN987 "), NOW);

        assertThat(order.getStatus()).isEqualTo(OrderStatus.SHIPPED);
        assertThat(order.getTrackingNo()).isEqualTo("VN987");
        verify(orders).save(order);
    }

    @Test
    @SuppressWarnings("unchecked")
    void shippedOrder_isDelivered_savedThenAnnounced() {
        Order order = givenOrder(OrderStatus.SHIPPED);

        advancer.advance(ORDER, command(StaffTransition.DELIVERED, null), NOW);

        assertThat(order.getStatus()).isEqualTo(OrderStatus.DELIVERED);
        assertThat(order.getDeliveredAt()).isEqualTo(NOW);
        InOrder steps = inOrder(orders, events);
        steps.verify(orders).save(order);
        ArgumentCaptor<List<DomainEvent>> published = ArgumentCaptor.forClass(List.class);
        steps.verify(events).publishAll(published.capture());
        assertThat(published.getValue()).singleElement().isInstanceOf(OrderDeliveredEvent.class);
    }

    @Test
    void skippingAStep_isRefused_andNothingIsSaved() {
        givenOrder(OrderStatus.PAID);

        assertThatThrownBy(
                        () -> advancer.advance(ORDER, command(StaffTransition.SHIPPED, "VN1"), NOW))
                .isInstanceOf(InvalidOrderTransitionException.class);
        verify(orders, never()).save(any());
    }

    @Test
    void cancelling_isNotItsJob() {
        givenOrder(OrderStatus.PROCESSING);

        assertThatThrownBy(
                        () ->
                                advancer.advance(
                                        ORDER, command(StaffTransition.CANCELLED, null), NOW))
                .isInstanceOf(IllegalArgumentException.class);
        verify(orders, never()).save(any());
    }

    @Test
    void orderGoneMeanwhile_isABug() {
        when(orders.findById(ORDER)).thenReturn(Optional.empty());

        assertThatThrownBy(
                        () ->
                                advancer.advance(
                                        ORDER, command(StaffTransition.PROCESSING, null), NOW))
                .isInstanceOf(IllegalStateException.class);
    }

    private static TransitionOrderCommand command(StaffTransition to, String trackingNo) {
        return new TransitionOrderCommand(NUMBER.value(), null, to, trackingNo, null, STAFF);
    }

    private Order givenOrder(OrderStatus status) {
        Order order =
                Order.builder()
                        .id(ORDER)
                        .number(NUMBER)
                        .customerId(UUID.randomUUID())
                        .paymentMethod(PaymentMethod.CARD)
                        .paymentRef("pi_32")
                        .placedAt(NOW.minusSeconds(3600))
                        .status(status)
                        .build();
        when(orders.findById(ORDER)).thenReturn(Optional.of(order));
        return order;
    }
}
