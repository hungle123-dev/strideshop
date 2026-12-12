package com.strideshop.payment.application.service;

import static com.strideshop.payment.application.service.PaymentFixtures.NOW;
import static com.strideshop.payment.application.service.PaymentFixtures.NUMBER;
import static com.strideshop.payment.application.service.PaymentFixtures.ORDER;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import com.strideshop.payment.application.dto.PaymentSettlement;
import com.strideshop.payment.application.dto.ProviderPaymentStatus;
import com.strideshop.payment.application.port.driven.PaymentProviderPort;
import com.strideshop.payment.application.port.driven.PaymentRepositoryPort;
import com.strideshop.payment.application.service.PaymentRecorder.Confirmed;
import com.strideshop.payment.domain.exception.PaymentProviderUnavailableException;
import com.strideshop.payment.domain.model.Payment;
import com.strideshop.payment.domain.model.PaymentConfirmation;
import com.strideshop.payment.domain.model.PaymentProvider;

/** ORD-07, BD-10, ADR-0010: an order is closed only once its money can no longer arrive. */
class SettlePaymentServiceTest {

    private static final String REF = "pi_fake_open";

    private final PaymentRepositoryPort payments = mock(PaymentRepositoryPort.class);
    private final PaymentProviderPort provider = mock(PaymentProviderPort.class);
    private final PaymentRecorder recorder = mock(PaymentRecorder.class);
    private final LatePaymentRefunder refunder = mock(LatePaymentRefunder.class);
    private final SettlePaymentService service =
            new SettlePaymentService(payments, new PaymentProviders(provider), recorder, refunder);

    @BeforeEach
    void fakeProvider() {
        when(provider.provider()).thenReturn(PaymentProvider.FAKE);
    }

    private Payment given(Payment payment) {
        when(payments.findByOrderId(ORDER)).thenReturn(Optional.of(payment));
        return payment;
    }

    @Test
    void noAttempt_isClosable_withoutAskingTheProvider() {
        given(PaymentFixtures.awaiting());

        assertThat(service.settle(ORDER)).isEqualTo(PaymentSettlement.CLOSABLE);
        verify(provider, never()).status(any(), any());
        verifyNoInteractions(recorder);
    }

    @Test
    void attemptsAllCanceledBefore_isClosable_withoutAskingAgain() {
        Payment payment = given(PaymentFixtures.withOpenAttempt(REF));
        payment.attemptCanceled(REF, NOW);

        assertThat(service.settle(ORDER)).isEqualTo(PaymentSettlement.CLOSABLE);
        verify(provider, never()).status(any(), any());
    }

    @Test
    void alreadyClosed_isClosable() {
        Payment payment = PaymentFixtures.awaiting();
        payment.close(NOW);
        given(payment);

        assertThat(service.settle(ORDER)).isEqualTo(PaymentSettlement.CLOSABLE);
    }

    @Test
    void alreadyPaid_isPaid() {
        Payment payment = given(PaymentFixtures.withOpenAttempt(REF));
        payment.confirm(REF, NOW);

        assertThat(service.settle(ORDER)).isEqualTo(PaymentSettlement.PAID);
        verifyNoInteractions(recorder);
    }

    @Test
    void refundedButOrderStillWaiting_isLeftForAHuman() {
        Payment payment = given(PaymentFixtures.withOpenAttempt(REF));
        payment.confirm(REF, NOW);
        payment.refunded(REF, NOW);

        assertThat(service.settle(ORDER)).isEqualTo(PaymentSettlement.UNDECIDED);
        verifyNoInteractions(recorder);
    }

    @Test
    void openAttempt_isCanceledAtTheProvider_andRecordedAtOnce() {
        given(PaymentFixtures.withOpenAttempt(REF));
        when(provider.status(NUMBER, REF)).thenReturn(ProviderPaymentStatus.OPEN);
        when(provider.cancel(NUMBER, REF)).thenReturn(ProviderPaymentStatus.CANCELED);

        assertThat(service.settle(ORDER)).isEqualTo(PaymentSettlement.CLOSABLE);
        verify(recorder).attemptCanceled(REF);
    }

    @Test
    void canceledAtTheProviderAlready_isRecorded_withoutCancelingAgain() {
        given(PaymentFixtures.withOpenAttempt(REF));
        when(provider.status(NUMBER, REF)).thenReturn(ProviderPaymentStatus.CANCELED);

        assertThat(service.settle(ORDER)).isEqualTo(PaymentSettlement.CLOSABLE);
        verify(provider, never()).cancel(any(), any());
        verify(recorder).attemptCanceled(REF);
    }

    @Test
    void paidButNoWebhook_isConfirmedLikeTheWebhook() {
        given(PaymentFixtures.withOpenAttempt(REF));
        when(provider.status(NUMBER, REF)).thenReturn(ProviderPaymentStatus.SUCCEEDED);
        when(recorder.confirm(REF, null))
                .thenReturn(new Confirmed(PaymentConfirmation.PAID, NUMBER));

        assertThat(service.settle(ORDER)).isEqualTo(PaymentSettlement.PAID);
        verifyNoInteractions(refunder);
    }

    @Test
    void paidWhileCanceling_isConfirmed() {
        given(PaymentFixtures.withOpenAttempt(REF));
        when(provider.status(NUMBER, REF)).thenReturn(ProviderPaymentStatus.OPEN);
        when(provider.cancel(NUMBER, REF)).thenReturn(ProviderPaymentStatus.SUCCEEDED);
        when(recorder.confirm(REF, null))
                .thenReturn(new Confirmed(PaymentConfirmation.ALREADY_CONFIRMED, NUMBER));

        assertThat(service.settle(ORDER)).isEqualTo(PaymentSettlement.PAID);
    }

    @Test
    void paidAfterThePaymentClosed_isRefunded_andClosable() {
        given(PaymentFixtures.withOpenAttempt(REF));
        when(provider.status(NUMBER, REF)).thenReturn(ProviderPaymentStatus.SUCCEEDED);
        when(recorder.confirm(REF, null))
                .thenReturn(new Confirmed(PaymentConfirmation.REFUND_REQUIRED, NUMBER));

        assertThat(service.settle(ORDER)).isEqualTo(PaymentSettlement.CLOSABLE);
        verify(refunder).refund(REF);
    }

    @ParameterizedTest
    @EnumSource(
            value = ProviderPaymentStatus.class,
            names = {"PROCESSING", "OPEN"})
    void stillProcessingOrNotCancelable_isUndecided(ProviderPaymentStatus status) {
        given(PaymentFixtures.withOpenAttempt(REF));
        when(provider.status(NUMBER, REF)).thenReturn(status);
        when(provider.cancel(NUMBER, REF)).thenReturn(status);

        assertThat(service.settle(ORDER)).isEqualTo(PaymentSettlement.UNDECIDED);
        verifyNoInteractions(recorder);
    }

    @Test
    void providerDown_isUndecided() {
        given(PaymentFixtures.withOpenAttempt(REF));
        when(provider.status(NUMBER, REF))
                .thenThrow(new PaymentProviderUnavailableException(NUMBER, null));

        assertThat(service.settle(ORDER)).isEqualTo(PaymentSettlement.UNDECIDED);
        verifyNoInteractions(recorder);
    }

    @Test
    void oneOfTwoAttemptsUndecided_isUndecided_theOtherStillCanceled() {
        Payment payment = given(PaymentFixtures.withOpenAttempt("pi_a"));
        payment.recordAttempt(PaymentProvider.FAKE, "pi_b", NOW);
        when(provider.status(NUMBER, "pi_b")).thenReturn(ProviderPaymentStatus.PROCESSING);
        when(provider.status(NUMBER, "pi_a")).thenReturn(ProviderPaymentStatus.CANCELED);

        assertThat(service.settle(ORDER)).isEqualTo(PaymentSettlement.UNDECIDED);
        verify(recorder).attemptCanceled("pi_a");
    }

    @Test
    void attemptOfAnotherProvider_isUndecided_withoutAskingOrThrowing() {
        // e.g. FAKE attempts left from local runs, then STRIPE_SECRET_KEY was set
        Payment payment = given(PaymentFixtures.awaiting());
        payment.recordAttempt(PaymentProvider.STRIPE, "pi_3Real", NOW);

        assertThat(service.settle(ORDER)).isEqualTo(PaymentSettlement.UNDECIDED);
        verify(provider, never()).status(any(), any());
        verifyNoInteractions(recorder);
    }

    @Test
    void noPayment_isAnInconsistency() {
        when(payments.findByOrderId(ORDER)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.settle(ORDER)).isInstanceOf(IllegalStateException.class);
    }
}
