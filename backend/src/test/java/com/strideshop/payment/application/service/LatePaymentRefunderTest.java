package com.strideshop.payment.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.mockito.InOrder;

import com.strideshop.payment.application.dto.RefundOutcome;
import com.strideshop.payment.application.port.driven.PaymentProviderPort;
import com.strideshop.payment.application.port.driven.PaymentRepositoryPort;
import com.strideshop.payment.domain.exception.PaymentProviderUnavailableException;
import com.strideshop.payment.domain.model.Payment;
import com.strideshop.payment.domain.model.PaymentProvider;

/** BD-11, ADR-0010: money for a payment no longer accepted goes back, in full. */
class LatePaymentRefunderTest {

    private final PaymentRepositoryPort payments = mock(PaymentRepositoryPort.class);
    private final PaymentProviderPort provider = mock(PaymentProviderPort.class);
    private final PaymentRecorder recorder = mock(PaymentRecorder.class);
    private final LatePaymentRefunder refunder =
            new LatePaymentRefunder(payments, new PaymentProviders(provider), recorder);

    @Test
    void refundsAtTheProvider_thenRecordsIt() {
        when(provider.provider()).thenReturn(PaymentProvider.FAKE);
        Payment payment = PaymentFixtures.withOpenAttempt("pi_late");
        when(payments.findByProviderRef("pi_late")).thenReturn(Optional.of(payment));
        when(provider.refund(PaymentFixtures.NUMBER, "pi_late")).thenReturn(RefundOutcome.DONE);

        assertThat(refunder.refund("pi_late")).isTrue();

        InOrder order = inOrder(provider, recorder);
        order.verify(provider).refund(PaymentFixtures.NUMBER, "pi_late");
        order.verify(recorder).refunded("pi_late");
    }

    @Test
    void refundStillProcessing_recordsNothing_theDebtStaysForTheJob() {
        // REV-08: accepted by the provider is not refunded
        when(provider.provider()).thenReturn(PaymentProvider.FAKE);
        Payment payment = PaymentFixtures.withOpenAttempt("pi_late");
        when(payments.findByProviderRef("pi_late")).thenReturn(Optional.of(payment));
        when(provider.refund(PaymentFixtures.NUMBER, "pi_late")).thenReturn(RefundOutcome.PENDING);

        assertThat(refunder.refund("pi_late")).isFalse();
        verify(recorder, never()).refunded("pi_late");
    }

    @Test
    void providerDown_recordsNothing_soTheWebhookRetries() {
        when(provider.provider()).thenReturn(PaymentProvider.FAKE);
        Payment payment = PaymentFixtures.withOpenAttempt("pi_late");
        when(payments.findByProviderRef("pi_late")).thenReturn(Optional.of(payment));
        doThrow(new PaymentProviderUnavailableException(PaymentFixtures.NUMBER, null))
                .when(provider)
                .refund(PaymentFixtures.NUMBER, "pi_late");

        assertThatThrownBy(() -> refunder.refund("pi_late"))
                .isInstanceOf(PaymentProviderUnavailableException.class);
        verify(recorder, never()).refunded("pi_late");
    }

    @Test
    void unknownAttempt_isAnError() {
        when(payments.findByProviderRef("pi_x")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> refunder.refund("pi_x")).isInstanceOf(IllegalStateException.class);
    }
}
