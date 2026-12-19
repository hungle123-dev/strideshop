package com.strideshop.payment.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import com.strideshop.payment.application.port.driven.LateRefundsPort;
import com.strideshop.payment.application.port.driven.PendingRefundsPort;
import com.strideshop.payment.application.port.driving.RefundPaymentUseCase;
import com.strideshop.payment.application.port.driving.RetryPendingRefundsUseCase.RefundRun;
import com.strideshop.payment.domain.exception.PaymentProviderUnavailableException;

/**
 * ORD-09, M4 plan D-8, REV-08: the job pays back what is still owed, for cancelled orders and for
 * late money; one failure does not stop the rest, and a refund the provider is still processing
 * stays owed.
 */
class RetryPendingRefundsServiceTest {

    private final PendingRefundsPort pending = mock(PendingRefundsPort.class);
    private final LateRefundsPort late = mock(LateRefundsPort.class);
    private final RefundPaymentUseCase refund = mock(RefundPaymentUseCase.class);
    private final LatePaymentRefunder lateRefunder = mock(LatePaymentRefunder.class);
    private final RetryPendingRefundsService service =
            new RetryPendingRefundsService(pending, late, refund, lateRefunder);

    @Test
    void refundsEachOwedPayment_andCountsDonePendingAndFailed() {
        UUID first = UUID.randomUUID();
        UUID failing = UUID.randomUUID();
        UUID processing = UUID.randomUUID();
        when(pending.pendingRefundOrderIds(50)).thenReturn(List.of(first, failing, processing));
        when(refund.refund(first)).thenReturn(true);
        doThrow(new PaymentProviderUnavailableException("SS-2026-000001", null))
                .when(refund)
                .refund(failing);
        when(refund.refund(processing)).thenReturn(false);

        RefundRun run = service.retryPending(50);

        assertThat(run).isEqualTo(new RefundRun(1, 1, 1));
        verify(refund).refund(processing);
    }

    @Test
    void lateMoney_isRefundedByTheJob_notOnlyByWebhookRedelivery() {
        when(late.owed(50)).thenReturn(List.of("pi_late", "pi_slow"));
        when(lateRefunder.refund("pi_late")).thenReturn(true);
        when(lateRefunder.refund("pi_slow")).thenReturn(false);

        assertThat(service.retryPending(50)).isEqualTo(new RefundRun(1, 1, 0));
        verify(lateRefunder).refund("pi_late");
    }

    @Test
    void nothingOwed_isAnEmptyRun() {
        when(pending.pendingRefundOrderIds(10)).thenReturn(List.of());
        when(late.owed(10)).thenReturn(List.of());

        assertThat(service.retryPending(10)).isEqualTo(new RefundRun(0, 0, 0));
        verifyNoInteractions(refund, lateRefunder);
    }
}
