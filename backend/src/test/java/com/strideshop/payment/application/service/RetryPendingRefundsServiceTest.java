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

import com.strideshop.payment.application.port.driven.PendingRefundsPort;
import com.strideshop.payment.application.port.driving.RefundPaymentUseCase;
import com.strideshop.payment.application.port.driving.RetryPendingRefundsUseCase.RefundRun;
import com.strideshop.payment.domain.exception.PaymentProviderUnavailableException;

/**
 * ORD-09, M4 plan D-8: the job pays back what is still owed; one failure does not stop the rest.
 */
class RetryPendingRefundsServiceTest {

    private final PendingRefundsPort pending = mock(PendingRefundsPort.class);
    private final RefundPaymentUseCase refund = mock(RefundPaymentUseCase.class);
    private final RetryPendingRefundsService service =
            new RetryPendingRefundsService(pending, refund);

    @Test
    void refundsEachOwedPayment_andCountsTheFailures() {
        UUID first = UUID.randomUUID();
        UUID failing = UUID.randomUUID();
        UUID last = UUID.randomUUID();
        when(pending.pendingRefundOrderIds(50)).thenReturn(List.of(first, failing, last));
        doThrow(new PaymentProviderUnavailableException("SS-2026-000001", null))
                .when(refund)
                .refund(failing);

        RefundRun run = service.retryPending(50);

        assertThat(run).isEqualTo(new RefundRun(2, 1));
        verify(refund).refund(first);
        verify(refund).refund(last);
    }

    @Test
    void nothingOwed_isAnEmptyRun() {
        when(pending.pendingRefundOrderIds(10)).thenReturn(List.of());

        assertThat(service.retryPending(10)).isEqualTo(new RefundRun(0, 0));
        verifyNoInteractions(refund);
    }
}
