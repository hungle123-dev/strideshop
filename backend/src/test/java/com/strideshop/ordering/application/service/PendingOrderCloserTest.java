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
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;

import com.strideshop.common.domain.event.DomainEvent;
import com.strideshop.common.domain.event.DomainEventPublisher;
import com.strideshop.inventory.application.port.driving.LockStockUseCase;
import com.strideshop.inventory.application.port.driving.ReleaseReservationUseCase;
import com.strideshop.ordering.application.port.driven.OrderRepositoryPort;
import com.strideshop.ordering.domain.event.OrderCancelledEvent;
import com.strideshop.ordering.domain.exception.PreviousOrderPaidException;
import com.strideshop.ordering.domain.exception.PreviousOrderPaymentPendingException;
import com.strideshop.ordering.domain.model.Order;
import com.strideshop.ordering.domain.model.OrderNumber;
import com.strideshop.ordering.domain.model.OrderStatus;
import com.strideshop.ordering.domain.model.PaymentMethod;
import com.strideshop.payment.application.dto.PaymentClosing;
import com.strideshop.payment.application.port.driving.ClosePaymentUseCase;

/** ORD-07: release the hold and close the order, only once its payment could be closed. */
class PendingOrderCloserTest {

    private static final Instant NOW = Instant.parse("2026-12-12T10:20:00Z");
    private static final OrderNumber NUMBER = OrderNumber.of(2026, 11);
    private static final UUID ORDER = UUID.fromString("0a000000-0000-4000-8000-000000000011");

    private OrderRepositoryPort orders;
    private LockStockUseCase lockStock;
    private ClosePaymentUseCase closePayment;
    private ReleaseReservationUseCase releaseReservation;
    private DomainEventPublisher events;
    private PendingOrderCloser closer;

    @BeforeEach
    void setUp() {
        orders = mock(OrderRepositoryPort.class);
        lockStock = mock(LockStockUseCase.class);
        closePayment = mock(ClosePaymentUseCase.class);
        releaseReservation = mock(ReleaseReservationUseCase.class);
        events = mock(DomainEventPublisher.class);
        closer =
                new PendingOrderCloser(orders, lockStock, closePayment, releaseReservation, events);
        when(closePayment.close(ORDER)).thenReturn(PaymentClosing.CLOSED);
    }

    @Nested
    class Expire {

        @Test
        void closesThePayment_releasesTheHold_andExpires() {
            Order order = givenOrder(OrderStatus.PENDING_PAYMENT);

            assertThat(closer.expire(ORDER, NOW)).isTrue();

            assertThat(order.getStatus()).isEqualTo(OrderStatus.EXPIRED);
            assertThat(order.getHistory().getLast().at()).isEqualTo(NOW);
            verify(closePayment).close(ORDER);
            verify(releaseReservation).release(ORDER);
            verify(orders).save(order);
            verify(events).publishAll(List.of());
        }

        @ParameterizedTest
        @EnumSource(
                value = OrderStatus.class,
                names = {"PAID", "EXPIRED", "CANCELLED"})
        void orderNoLongerPending_isLeftAlone(OrderStatus status) {
            givenOrder(status);

            assertThat(closer.expire(ORDER, NOW)).isFalse();
            verifyNoInteractions(closePayment, releaseReservation, events);
            verify(orders, never()).save(any());
        }

        @Test
        void paymentStartedAfterItWasSettled_isLeftForTheNextRun() {
            // an attempt opened after the job asked the provider: it may still pay
            Order order = givenOrder(OrderStatus.PENDING_PAYMENT);
            when(closePayment.close(ORDER)).thenReturn(PaymentClosing.ATTEMPT_OPEN);

            assertThat(closer.expire(ORDER, NOW)).isFalse();
            assertThat(order.getStatus()).isEqualTo(OrderStatus.PENDING_PAYMENT);
            verifyNoInteractions(releaseReservation, events);
        }

        @Test
        void paidJustAfterTheOrderWasRead_isLeftAlone() {
            Order order = givenOrder(OrderStatus.PENDING_PAYMENT);
            when(closePayment.close(ORDER)).thenReturn(PaymentClosing.PAID);

            assertThat(closer.expire(ORDER, NOW)).isFalse();
            assertThat(order.getStatus()).isEqualTo(OrderStatus.PENDING_PAYMENT);
            verifyNoInteractions(releaseReservation, events);
            verify(orders, never()).save(any());
        }

        @Test
        void releaseFails_propagates_andTheOrderIsNotSaved() {
            givenOrder(OrderStatus.PENDING_PAYMENT);
            doThrow(new IllegalStateException("No reservation"))
                    .when(releaseReservation)
                    .release(ORDER);

            assertThatThrownBy(() -> closer.expire(ORDER, NOW))
                    .isInstanceOf(IllegalStateException.class);
            verify(orders, never()).save(any());
            verifyNoInteractions(events);
        }

        @Test
        void unknownOrder_fails() {
            when(orders.findById(ORDER)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> closer.expire(ORDER, NOW))
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining(ORDER.toString());
        }
    }

    @Nested
    class Supersede {

        @Test
        void cancelsTheOldOrder_releasesItsHold_andAnnouncesIt() {
            Order order = givenOrder(OrderStatus.PENDING_PAYMENT);

            closer.supersede(ORDER, NOW);

            assertThat(order.getStatus()).isEqualTo(OrderStatus.CANCELLED);
            assertThat(order.getHistory().getLast().note()).isEqualTo("superseded by a new order");
            assertThat(order.isRefundRequired()).isFalse();
            verify(releaseReservation).release(ORDER);
            verify(orders).save(order);
            assertThat(published())
                    .singleElement()
                    .isInstanceOfSatisfying(
                            OrderCancelledEvent.class,
                            event -> assertThat(event.orderId()).isEqualTo(ORDER));
        }

        @Test
        void oldOrderPaidMeanwhile_isAConflict() {
            givenOrder(OrderStatus.PAID);

            assertThatThrownBy(() -> closer.supersede(ORDER, NOW))
                    .isInstanceOf(PreviousOrderPaidException.class)
                    .hasMessageContaining(NUMBER.value());
            verifyNoInteractions(releaseReservation);
        }

        @ParameterizedTest
        @EnumSource(
                value = OrderStatus.class,
                names = {"EXPIRED", "CANCELLED"})
        void oldOrderClosedMeanwhile_isFine(OrderStatus status) {
            givenOrder(status);

            closer.supersede(ORDER, NOW);

            verifyNoInteractions(releaseReservation, events);
        }

        @Test
        void oldOrderPaidJustAfterItWasRead_isAConflict_not500() {
            givenOrder(OrderStatus.PENDING_PAYMENT);
            when(closePayment.close(ORDER)).thenReturn(PaymentClosing.PAID);

            assertThatThrownBy(() -> closer.supersede(ORDER, NOW))
                    .isInstanceOf(PreviousOrderPaidException.class);
            verifyNoInteractions(releaseReservation);
        }

        @Test
        void oldOrderGotANewAttempt_askToTryAgain() {
            givenOrder(OrderStatus.PENDING_PAYMENT);
            when(closePayment.close(ORDER)).thenReturn(PaymentClosing.ATTEMPT_OPEN);

            assertThatThrownBy(() -> closer.supersede(ORDER, NOW))
                    .isInstanceOf(PreviousOrderPaymentPendingException.class)
                    .hasFieldOrPropertyWithValue("code", "PREVIOUS_ORDER_PAYMENT_PENDING")
                    .hasMessageContaining(NUMBER.value());
            verifyNoInteractions(releaseReservation);
        }
    }

    /** ORD-09: a member cancels an order still waiting for money that can no longer come. */
    @Nested
    class Cancel {

        @Test
        void closesThePayment_releasesTheHold_andCancels() {
            Order order = givenOrder(OrderStatus.PENDING_PAYMENT);

            assertThat(closer.cancel(ORDER, NOW)).isEqualTo(PendingOrderCloser.Closing.CLOSED);

            assertThat(order.getStatus()).isEqualTo(OrderStatus.CANCELLED);
            assertThat(order.getHistory().getLast().note()).isEqualTo("cancelled by customer");
            assertThat(order.getHistory().getLast().by()).isEqualTo(order.getCustomerId());
            assertThat(order.isRefundRequired()).isFalse();
            verify(closePayment).close(ORDER);
            verify(releaseReservation).release(ORDER);
            verify(orders).save(order);
        }

        /** REV-06: the lock order OrderPlacer uses. Payment first would deadlock with it. */
        @Test
        void locksStockBeforeThePayment() {
            givenOrder(OrderStatus.PENDING_PAYMENT);

            closer.cancel(ORDER, NOW);

            InOrder locks = inOrder(lockStock, closePayment, releaseReservation);
            locks.verify(lockStock).lock(any());
            locks.verify(closePayment).close(ORDER);
            locks.verify(releaseReservation).release(ORDER);
        }

        @Test
        void paidMeanwhile_isLeftForTheCaller() {
            givenOrder(OrderStatus.PAID);

            assertThat(closer.cancel(ORDER, NOW)).isEqualTo(PendingOrderCloser.Closing.PAID);
            verifyNoInteractions(closePayment, releaseReservation);
        }
    }

    private Order givenOrder(OrderStatus status) {
        Order order =
                Order.builder()
                        .id(ORDER)
                        .number(NUMBER)
                        .paymentMethod(PaymentMethod.CARD)
                        .placedAt(NOW.minusSeconds(20 * 60))
                        .status(status)
                        .build();
        when(orders.findById(ORDER)).thenReturn(Optional.of(order));
        return order;
    }

    @SuppressWarnings("unchecked")
    private List<DomainEvent> published() {
        ArgumentCaptor<List<DomainEvent>> captor = ArgumentCaptor.forClass(List.class);
        verify(events).publishAll(captor.capture());
        return captor.getValue();
    }
}
