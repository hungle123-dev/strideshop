package com.strideshop.ordering.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.strideshop.inventory.application.port.driving.DeferOverdueHoldUseCase;
import com.strideshop.inventory.application.port.driving.FindOverdueHoldsUseCase;
import com.strideshop.ordering.application.port.driven.OrderRepositoryPort;
import com.strideshop.ordering.application.port.driving.ExpireOverdueOrdersUseCase;
import com.strideshop.ordering.application.port.driving.ExpireOverdueOrdersUseCase.ExpiryRun;
import com.strideshop.ordering.domain.model.Order;
import com.strideshop.ordering.domain.model.OrderNumber;
import com.strideshop.ordering.domain.model.OrderStatus;
import com.strideshop.ordering.domain.model.PaymentMethod;
import com.strideshop.payment.application.dto.PaymentSettlement;
import com.strideshop.payment.application.port.driving.SettlePaymentUseCase;

/** ORD-07: one pass of the expiry job over the overdue holds. */
class ExpireOverdueOrdersServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-12T10:20:00Z");
    private static final int LIMIT = 50;

    private static final Instant RECHECK = NOW.plus(ExpireOverdueOrdersService.RECHECK_AFTER);

    private FindOverdueHoldsUseCase overdueHolds;
    private DeferOverdueHoldUseCase deferHold;
    private OrderRepositoryPort orders;
    private SettlePaymentUseCase settlePayment;
    private PendingOrderCloser closer;
    private Clock clock;
    private ExpireOverdueOrdersService service;

    @BeforeEach
    void setUp() {
        overdueHolds = mock(FindOverdueHoldsUseCase.class);
        deferHold = mock(DeferOverdueHoldUseCase.class);
        orders = mock(OrderRepositoryPort.class);
        settlePayment = mock(SettlePaymentUseCase.class);
        closer = mock(PendingOrderCloser.class);
        clock = mock(Clock.class);
        when(clock.instant()).thenReturn(NOW);
        service =
                new ExpireOverdueOrdersService(
                        overdueHolds, deferHold, orders, settlePayment, closer, clock);
    }

    @Test
    void nothingOverdue_doesNothing() {
        when(overdueHolds.overdueOrderIds(NOW, LIMIT)).thenReturn(List.of());

        assertThat(service.expireOverdue(NOW, LIMIT)).isEqualTo(new ExpiryRun(0, 0, 0, 0));
        verifyNoInteractions(orders, settlePayment, closer);
    }

    @Test
    void eachOverdueOrder_endsByWhatThePaymentSays() {
        Order canceled = givenPendingOrder(1);
        Order paid = givenPendingOrder(2);
        Order undecided = givenPendingOrder(3);
        Order paymentStartedMeanwhile = givenPendingOrder(4);
        when(overdueHolds.overdueOrderIds(NOW, LIMIT))
                .thenReturn(
                        List.of(
                                canceled.getId(),
                                paid.getId(),
                                undecided.getId(),
                                paymentStartedMeanwhile.getId()));
        when(settlePayment.settle(canceled.getId())).thenReturn(PaymentSettlement.CLOSABLE);
        when(settlePayment.settle(paid.getId())).thenReturn(PaymentSettlement.PAID);
        when(settlePayment.settle(undecided.getId())).thenReturn(PaymentSettlement.UNDECIDED);
        when(settlePayment.settle(paymentStartedMeanwhile.getId()))
                .thenReturn(PaymentSettlement.CLOSABLE);
        when(closer.expire(canceled.getId(), NOW)).thenReturn(true);
        when(closer.expire(paymentStartedMeanwhile.getId(), NOW)).thenReturn(false);

        assertThat(service.expireOverdue(NOW, LIMIT)).isEqualTo(new ExpiryRun(1, 1, 2, 0));
        verify(closer, never()).expire(paid.getId(), NOW);
        verify(closer, never()).expire(undecided.getId(), NOW);
        // postponed holds sit out the next batches, so they cannot crowd out other overdue ones
        verify(deferHold).defer(undecided.getId(), RECHECK);
        verify(deferHold).defer(paymentStartedMeanwhile.getId(), RECHECK);
        verify(deferHold, never()).defer(canceled.getId(), RECHECK);
        verify(deferHold, never()).defer(paid.getId(), RECHECK);
    }

    @Test
    void oneFailingOrder_doesNotStopTheBatch() {
        Order broken = givenPendingOrder(1);
        Order fine = givenPendingOrder(2);
        when(overdueHolds.overdueOrderIds(NOW, LIMIT))
                .thenReturn(List.of(broken.getId(), fine.getId()));
        when(settlePayment.settle(broken.getId())).thenThrow(new IllegalStateException("boom"));
        when(settlePayment.settle(fine.getId())).thenReturn(PaymentSettlement.CLOSABLE);
        when(closer.expire(fine.getId(), NOW)).thenReturn(true);

        assertThat(service.expireOverdue(NOW, LIMIT)).isEqualTo(new ExpiryRun(1, 0, 0, 1));
        verify(deferHold).defer(broken.getId(), RECHECK);
    }

    @Test
    void deferFailing_doesNotStopTheBatchEither() {
        Order broken = givenPendingOrder(1);
        Order fine = givenPendingOrder(2);
        when(overdueHolds.overdueOrderIds(NOW, LIMIT))
                .thenReturn(List.of(broken.getId(), fine.getId()));
        when(settlePayment.settle(broken.getId())).thenThrow(new IllegalStateException("boom"));
        when(deferHold.defer(broken.getId(), RECHECK)).thenThrow(new IllegalStateException("db"));
        when(settlePayment.settle(fine.getId())).thenReturn(PaymentSettlement.CLOSABLE);
        when(closer.expire(fine.getId(), NOW)).thenReturn(true);

        assertThat(service.expireOverdue(NOW, LIMIT)).isEqualTo(new ExpiryRun(1, 0, 0, 1));
    }

    @Test
    void orderEndedJustAfterTheBatchWasRead_isSkipped_notAFailure() {
        // webhook committed PAID in between: the hold is committed, deferring finds no ACTIVE row
        Order paid = order(1, OrderStatus.PAID);
        when(overdueHolds.overdueOrderIds(NOW, LIMIT)).thenReturn(List.of(paid.getId()));
        when(deferHold.defer(paid.getId(), RECHECK)).thenReturn(false);

        assertThat(service.expireOverdue(NOW, LIMIT)).isEqualTo(new ExpiryRun(0, 0, 0, 0));
        verifyNoInteractions(settlePayment, closer);
    }

    @Test
    void orderEndedButItsHoldStillActive_isCountedAsFailed_andDeferred() {
        // the hold should have been committed or released with the order: data to look at
        Order paid = order(1, OrderStatus.PAID);
        when(overdueHolds.overdueOrderIds(NOW, LIMIT)).thenReturn(List.of(paid.getId()));
        when(deferHold.defer(paid.getId(), RECHECK)).thenReturn(true);

        assertThat(service.expireOverdue(NOW, LIMIT).failed()).isEqualTo(1);
        verifyNoInteractions(settlePayment, closer);
    }

    @Test
    void holdWithoutOrder_isCountedAsFailed() {
        UUID orphan = UUID.randomUUID();
        when(overdueHolds.overdueOrderIds(NOW, LIMIT)).thenReturn(List.of(orphan));
        when(orders.findById(orphan)).thenReturn(Optional.empty());

        assertThat(service.expireOverdue(NOW, LIMIT).failed()).isEqualTo(1);
        verify(settlePayment, never()).settle(any());
    }

    @Test
    void outOfTime_stopsBeforeTheNextOrder_andLeavesItOverdue() {
        // TD-15: mỗi đơn có thể gọi cổng; hết ngân sách thì dừng trước khi job mất khóa
        Order first = givenPendingOrder(1);
        Order left = givenPendingOrder(2);
        when(clock.instant())
                .thenReturn(NOW, NOW, NOW.plus(ExpireOverdueOrdersUseCase.WORK_BUDGET));
        when(overdueHolds.overdueOrderIds(NOW, LIMIT))
                .thenReturn(List.of(first.getId(), left.getId()));
        when(settlePayment.settle(first.getId())).thenReturn(PaymentSettlement.CLOSABLE);
        when(closer.expire(first.getId(), NOW)).thenReturn(true);

        assertThat(service.expireOverdue(NOW, LIMIT)).isEqualTo(new ExpiryRun(1, 0, 0, 0));
        verify(settlePayment, never()).settle(left.getId());
        verify(deferHold, never()).defer(any(), any());
    }

    private Order givenPendingOrder(int seq) {
        return order(seq, OrderStatus.PENDING_PAYMENT);
    }

    private Order order(int seq, OrderStatus status) {
        Order order =
                Order.builder()
                        .id(UUID.randomUUID())
                        .number(OrderNumber.of(2026, seq))
                        .paymentMethod(PaymentMethod.CARD)
                        .placedAt(NOW.minusSeconds(20 * 60))
                        .status(status)
                        .build();
        when(orders.findById(order.getId())).thenReturn(Optional.of(order));
        return order;
    }
}
