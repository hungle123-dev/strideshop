package com.strideshop.payment.application.service;

import static com.strideshop.payment.application.service.PaymentFixtures.NOW;
import static com.strideshop.payment.application.service.PaymentFixtures.NUMBER;
import static com.strideshop.payment.application.service.PaymentFixtures.ORDER;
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

import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.InOrder;

import com.strideshop.payment.application.dto.RefundOutcome;
import com.strideshop.payment.application.port.driven.PaymentProviderPort;
import com.strideshop.payment.application.port.driven.PaymentRepositoryPort;
import com.strideshop.payment.domain.exception.PaymentProviderUnavailableException;
import com.strideshop.payment.domain.model.Payment;
import com.strideshop.payment.domain.model.PaymentProvider;

/** ORD-09, ADR-0013: the refund owed is paid back at the provider, then recorded. */
class RefundPaymentServiceTest {

    private final PaymentRepositoryPort payments = mock(PaymentRepositoryPort.class);
    private final PaymentProviderPort provider = mock(PaymentProviderPort.class);
    private final PaymentRecorder recorder = mock(PaymentRecorder.class);
    private final RefundPaymentService service =
            new RefundPaymentService(payments, new PaymentProviders(provider), recorder);

    @BeforeEach
    void fakeProvider() {
        when(provider.provider()).thenReturn(PaymentProvider.FAKE);
    }

    @Test
    void refundOwed_refundsThePaidAttemptAtTheProvider_thenRecordsIt() {
        given(paid("pi_1", true));
        when(provider.refund(NUMBER, "pi_1")).thenReturn(RefundOutcome.DONE);

        assertThat(service.refund(ORDER)).isTrue();

        InOrder order = inOrder(provider, recorder);
        order.verify(provider).refund(NUMBER, "pi_1");
        order.verify(recorder).refunded("pi_1");
    }

    @Test
    void refundStillProcessingAtTheProvider_staysOwed() {
        // REV-08: Stripe may hold a refund as pending (balance too low) or fail it later
        given(paid("pi_1", true));
        when(provider.refund(NUMBER, "pi_1")).thenReturn(RefundOutcome.PENDING);

        assertThat(service.refund(ORDER)).isFalse();
        verifyNoInteractions(recorder);
    }

    @Test
    void refundGivenUpAtTheProvider_staysOwed_forReconciliation() {
        given(paid("pi_1", true));
        when(provider.refund(NUMBER, "pi_1")).thenReturn(RefundOutcome.FAILED);

        assertThat(service.refund(ORDER)).isFalse();
        verifyNoInteractions(recorder);
    }

    @Test
    void nothingOwed_callsNobody() {
        given(paid("pi_1", false));

        service.refund(ORDER);

        verify(provider, never()).refund(any(), any());
        verifyNoInteractions(recorder);
    }

    @Test
    void alreadyRefunded_callsNobody() {
        // the job and the call right after cancelling may both get here: the second does nothing
        Payment payment = paid("pi_1", true);
        payment.refunded("pi_1", NOW);
        given(payment);

        assertThat(service.refund(ORDER)).isTrue();

        verify(provider, never()).refund(any(), any());
        verifyNoInteractions(recorder);
    }

    @Test
    void providerDown_recordsNothing_soTheRefundStaysOwed() {
        given(paid("pi_1", true));
        doThrow(new PaymentProviderUnavailableException(NUMBER, null))
                .when(provider)
                .refund(NUMBER, "pi_1");

        assertThatThrownBy(() -> service.refund(ORDER))
                .isInstanceOf(PaymentProviderUnavailableException.class);
        verifyNoInteractions(recorder);
    }

    @Test
    void paidAtAnotherProvider_isRefused_withoutCallingThisOne() {
        when(provider.provider()).thenReturn(PaymentProvider.STRIPE);
        given(paid("pi_1", true));

        assertThatThrownBy(() -> service.refund(ORDER)).isInstanceOf(IllegalStateException.class);
        verify(provider, never()).refund(any(), any());
        verifyNoInteractions(recorder);
    }

    @Test
    void noPayment_isAProgrammingError() {
        UUID other = UUID.randomUUID();
        when(payments.findByOrderId(other)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.refund(other))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining(other.toString());
    }

    private void given(Payment payment) {
        when(payments.findByOrderId(ORDER)).thenReturn(Optional.of(payment));
    }

    private static Payment paid(String ref, boolean refundRequested) {
        Payment payment = PaymentFixtures.withOpenAttempt(ref);
        payment.confirm(ref, NOW.minusSeconds(60));
        if (refundRequested) {
            payment.requestRefund(NOW.minusSeconds(30));
        }
        return payment;
    }
}
