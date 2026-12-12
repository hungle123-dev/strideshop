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
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.mockito.ArgumentCaptor;

import com.strideshop.common.domain.event.DomainEvent;
import com.strideshop.common.domain.event.DomainEventPublisher;
import com.strideshop.inventory.application.port.driving.CommitReservationUseCase;
import com.strideshop.ordering.application.port.driven.OrderRepositoryPort;
import com.strideshop.ordering.domain.event.OrderPaidEvent;
import com.strideshop.ordering.domain.model.Order;
import com.strideshop.ordering.domain.model.OrderNumber;
import com.strideshop.ordering.domain.model.OrderStatus;
import com.strideshop.ordering.domain.model.PaymentMethod;

/** ORD-06, ADR-0012: the order side of a successful payment, in the payment's transaction. */
class MarkOrderPaidServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-12T10:05:00Z");
    private static final UUID ORDER = UUID.fromString("0a000000-0000-4000-8000-000000000031");
    private static final UUID CART = UUID.fromString("c0000000-0000-4000-8000-000000000031");

    private final OrderRepositoryPort orders = mock(OrderRepositoryPort.class);
    private final CommitReservationUseCase commitReservation = mock(CommitReservationUseCase.class);
    private final DomainEventPublisher events = mock(DomainEventPublisher.class);
    private final MarkOrderPaidService service =
            new MarkOrderPaidService(
                    orders, commitReservation, events, Clock.fixed(NOW, ZoneOffset.UTC));

    @Test
    void pendingOrder_isPaid_itsHoldCommitted_andAnnounced() {
        Order order = givenOrder(OrderStatus.PENDING_PAYMENT);

        service.markPaid(ORDER, " pi_3Paid ");

        assertThat(order.getStatus()).isEqualTo(OrderStatus.PAID);
        assertThat(order.getPaymentRef()).isEqualTo("pi_3Paid");
        assertThat(order.getHistory().getLast().at()).isEqualTo(NOW);
        verify(commitReservation).commit(ORDER);
        verify(orders).save(order);
        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<DomainEvent>> published = ArgumentCaptor.forClass(List.class);
        verify(events).publishAll(published.capture());
        assertThat(published.getValue())
                .singleElement()
                .isInstanceOfSatisfying(
                        OrderPaidEvent.class, event -> assertThat(event.cartId()).isEqualTo(CART));
    }

    @ParameterizedTest
    @EnumSource(
            value = OrderStatus.class,
            names = {"PAID", "EXPIRED", "CANCELLED"})
    void orderNoLongerWaiting_isAnInconsistency_soThePaymentRollsBack(OrderStatus status) {
        givenOrder(status);

        assertThatThrownBy(() -> service.markPaid(ORDER, "pi_3Paid"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining(status.name());
        verifyNoInteractions(commitReservation, events);
        verify(orders, never()).save(any());
    }

    @Test
    void unknownOrder_isAnInconsistency() {
        when(orders.findById(ORDER)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.markPaid(ORDER, "pi_3Paid"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining(ORDER.toString());
    }

    private Order givenOrder(OrderStatus status) {
        Order order =
                Order.builder()
                        .id(ORDER)
                        .number(OrderNumber.of(2026, 31))
                        .cartId(CART)
                        .paymentMethod(PaymentMethod.CARD)
                        .placedAt(NOW.minusSeconds(300))
                        .status(status)
                        .build();
        when(orders.findById(ORDER)).thenReturn(Optional.of(order));
        return order;
    }
}
