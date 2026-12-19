package com.strideshop.payment.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import com.strideshop.payment.application.port.driven.LateRefundsPort;
import com.strideshop.payment.application.port.driven.PendingRefundsPort;
import com.strideshop.payment.application.port.driving.RefundPaymentUseCase;
import com.strideshop.payment.application.port.driving.RetryPendingRefundsUseCase;
import com.strideshop.payment.application.port.driving.RetryPendingRefundsUseCase.RefundRun;
import com.strideshop.payment.domain.exception.PaymentProviderUnavailableException;

/**
 * ORD-09, M4 plan D-8, REV-08, PAY-01: the job pays back what is still owed, for cancelled orders
 * and for late money; one failure does not stop the rest, a refund that is not done is retried
 * later and later, and the run stops before the job loses its lock.
 */
class RetryPendingRefundsServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-20T10:00:00Z");

    private final PendingRefundsPort pending = mock(PendingRefundsPort.class);
    private final LateRefundsPort late = mock(LateRefundsPort.class);
    private final RefundPaymentUseCase refund = mock(RefundPaymentUseCase.class);
    private final LatePaymentRefunder lateRefunder = mock(LatePaymentRefunder.class);
    private final Clock clock = mock(Clock.class);
    private final RetryPendingRefundsService service =
            new RetryPendingRefundsService(pending, late, refund, lateRefunder, clock);

    private void clockReads(Instant first, Instant... then) {
        when(clock.instant()).thenReturn(first, then);
    }

    @Test
    void refundsEachOwedPayment_andCountsDonePendingAndFailed() {
        clockReads(NOW);
        UUID first = UUID.randomUUID();
        UUID failing = UUID.randomUUID();
        UUID processing = UUID.randomUUID();
        when(pending.due(NOW, 50))
                .thenReturn(
                        List.of(
                                new PendingRefundsPort.Due(first, 0),
                                new PendingRefundsPort.Due(failing, 0),
                                new PendingRefundsPort.Due(processing, 2)));
        when(refund.refund(first)).thenReturn(true);
        doThrow(new PaymentProviderUnavailableException("SS-2026-000001", null))
                .when(refund)
                .refund(failing);
        when(refund.refund(processing)).thenReturn(false);

        RefundRun run = service.retryPending(50);

        assertThat(run).isEqualTo(new RefundRun(1, 1, 1));
        verify(pending, never()).retryLater(eq(first), anyInt(), any());
        // khoản chưa xong được hẹn: lần chưa xong thứ 1 chờ 1 phút, thứ 3 chờ 30 phút
        verify(pending).retryLater(failing, 1, NOW.plus(Duration.ofMinutes(1)));
        verify(pending).retryLater(processing, 3, NOW.plus(Duration.ofMinutes(30)));
    }

    @Test
    void lateMoney_isRefundedByTheJob_andPostponedWhenNotDone() {
        clockReads(NOW);
        when(late.due(NOW, 50))
                .thenReturn(
                        List.of(
                                new LateRefundsPort.Due("pi_late", 0),
                                new LateRefundsPort.Due("pi_slow", 5)));
        when(lateRefunder.refund("pi_late")).thenReturn(true);
        when(lateRefunder.refund("pi_slow")).thenReturn(false);

        assertThat(service.retryPending(50)).isEqualTo(new RefundRun(1, 1, 0));
        verify(late).retryLater("pi_slow", 6, NOW.plus(Duration.ofHours(24)));
        verify(late, never()).retryLater(eq("pi_late"), anyInt(), any());
    }

    @Test
    void nothingOwed_isAnEmptyRun() {
        clockReads(NOW);
        when(pending.due(NOW, 10)).thenReturn(List.of());
        when(late.due(NOW, 10)).thenReturn(List.of());

        assertThat(service.retryPending(10)).isEqualTo(new RefundRun(0, 0, 0));
        verifyNoInteractions(refund, lateRefunder);
    }

    @Test
    void outOfTime_stopsBeforeTheNextRefund_andLeavesItDue() {
        UUID done = UUID.randomUUID();
        UUID left = UUID.randomUUID();
        // lần đọc: lúc bắt đầu, trước khoản 1, sau khi hẹn (không gọi), trước khoản 2 đã hết giờ
        clockReads(NOW, NOW, NOW.plus(RetryPendingRefundsUseCase.WORK_BUDGET));
        when(pending.due(NOW, 50))
                .thenReturn(
                        List.of(
                                new PendingRefundsPort.Due(done, 0),
                                new PendingRefundsPort.Due(left, 0)));
        when(late.due(NOW, 50)).thenReturn(List.of(new LateRefundsPort.Due("pi_late", 0)));
        when(refund.refund(done)).thenReturn(true);

        assertThat(service.retryPending(50)).isEqualTo(new RefundRun(1, 0, 0));
        verify(refund, never()).refund(left);
        verifyNoInteractions(lateRefunder);
        verify(pending, never()).retryLater(any(UUID.class), anyInt(), any());
    }

    @Test
    void postponeFailing_doesNotStopTheRun() {
        clockReads(NOW);
        UUID failing = UUID.randomUUID();
        UUID next = UUID.randomUUID();
        when(pending.due(NOW, 50))
                .thenReturn(
                        List.of(
                                new PendingRefundsPort.Due(failing, 0),
                                new PendingRefundsPort.Due(next, 0)));
        when(refund.refund(failing)).thenReturn(false);
        doThrow(new IllegalStateException("db down"))
                .when(pending)
                .retryLater(any(UUID.class), anyInt(), any());
        when(refund.refund(next)).thenReturn(true);

        assertThat(service.retryPending(50)).isEqualTo(new RefundRun(1, 1, 0));
    }

    @Test
    void backoff_growsThenStaysDaily() {
        assertThat(RetryPendingRefundsService.backoff(1)).isEqualTo(Duration.ofMinutes(1));
        assertThat(RetryPendingRefundsService.backoff(2)).isEqualTo(Duration.ofMinutes(5));
        assertThat(RetryPendingRefundsService.backoff(5)).isEqualTo(Duration.ofHours(6));
        assertThat(RetryPendingRefundsService.backoff(6)).isEqualTo(Duration.ofHours(24));
        assertThat(RetryPendingRefundsService.backoff(40)).isEqualTo(Duration.ofHours(24));
    }
}
