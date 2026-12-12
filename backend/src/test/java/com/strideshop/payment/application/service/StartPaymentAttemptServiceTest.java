package com.strideshop.payment.application.service;

import static com.strideshop.payment.application.service.PaymentFixtures.AMOUNT;
import static com.strideshop.payment.application.service.PaymentFixtures.NOW;
import static com.strideshop.payment.application.service.PaymentFixtures.NUMBER;
import static com.strideshop.payment.application.service.PaymentFixtures.ORDER;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.dao.OptimisticLockingFailureException;

import com.strideshop.payment.application.dto.PaymentAttemptView;
import com.strideshop.payment.application.dto.ProviderAttemptRequest;
import com.strideshop.payment.application.dto.ProviderAttemptView;
import com.strideshop.payment.application.dto.ProviderPaymentStatus;
import com.strideshop.payment.application.port.driven.PaymentProviderPort;
import com.strideshop.payment.application.port.driven.PaymentRepositoryPort;
import com.strideshop.payment.application.service.PaymentRecorder.Recorded;
import com.strideshop.payment.domain.exception.PaymentClosedException;
import com.strideshop.payment.domain.exception.PaymentProviderUnavailableException;
import com.strideshop.payment.domain.model.Payment;
import com.strideshop.payment.domain.model.PaymentProvider;

/** ORD-05, BD-14, ADR-0012: an attempt per payment step, reused while it is open. */
class StartPaymentAttemptServiceTest {

    private static final Recorded OPEN = new Recorded(true, true);
    private static final Recorded CLOSED_MEANWHILE = new Recorded(false, true);
    private static final ProviderAttemptView CREATED =
            new ProviderAttemptView(PaymentProvider.FAKE, "pi_new", "pi_new_secret");

    private final PaymentRepositoryPort payments = mock(PaymentRepositoryPort.class);
    private final PaymentProviderPort provider = mock(PaymentProviderPort.class);
    private final PaymentRecorder recorder = mock(PaymentRecorder.class);
    private final StartPaymentAttemptService service =
            new StartPaymentAttemptService(payments, new PaymentProviders(provider), recorder);

    @BeforeEach
    void fakeProvider() {
        when(provider.provider()).thenReturn(PaymentProvider.FAKE);
    }

    private Payment given(Payment payment) {
        when(payments.findByOrderId(ORDER)).thenReturn(Optional.of(payment));
        return payment;
    }

    @Test
    void noAttemptYet_createsOne_withAKeyFromThePaymentAndPosition_andRecordsIt() {
        Payment payment = given(PaymentFixtures.awaiting());
        when(provider.createAttempt(any())).thenReturn(CREATED);
        when(recorder.recordAttempt(ORDER, PaymentProvider.FAKE, "pi_new")).thenReturn(OPEN);

        PaymentAttemptView view = service.start(ORDER);

        assertThat(view).isEqualTo(new PaymentAttemptView("FAKE", "pi_new", "pi_new_secret"));
        verify(provider)
                .createAttempt(
                        new ProviderAttemptRequest(payment.getId() + "-1", ORDER, NUMBER, AMOUNT));
    }

    @Test
    void openAttempt_isResumed_notCreatedAgain() {
        given(PaymentFixtures.withOpenAttempt("pi_open"));
        when(provider.resumeAttempt(NUMBER, "pi_open"))
                .thenReturn(new ProviderAttemptView(PaymentProvider.FAKE, "pi_open", "pi_open_s"));

        assertThat(service.start(ORDER).clientSecret()).isEqualTo("pi_open_s");
        verify(provider, never()).createAttempt(any());
        verifyNoInteractions(recorder);
    }

    @Test
    void previousAttemptExpired_aNewOneGetsTheNextPosition() {
        Payment payment = given(PaymentFixtures.withOpenAttempt("pi_old"));
        payment.attemptCanceled("pi_old", NOW);
        when(provider.createAttempt(any())).thenReturn(CREATED);
        when(recorder.recordAttempt(ORDER, PaymentProvider.FAKE, "pi_new")).thenReturn(OPEN);

        service.start(ORDER);

        verify(provider)
                .createAttempt(
                        new ProviderAttemptRequest(payment.getId() + "-2", ORDER, NUMBER, AMOUNT));
    }

    @Test
    void paymentNoLongerAccepting_isRefused_beforeCallingTheProvider() {
        Payment payment = PaymentFixtures.awaiting();
        payment.close(NOW);
        given(payment);

        assertThatThrownBy(() -> service.start(ORDER))
                .isInstanceOf(PaymentClosedException.class)
                .hasFieldOrPropertyWithValue("code", "PAYMENT_CLOSED");
        verify(provider, never()).createAttempt(any());
    }

    @Test
    void closedWhileCreating_theAttemptIsKept_canceledAtTheProvider_andRefused() {
        given(PaymentFixtures.awaiting());
        when(provider.createAttempt(any())).thenReturn(CREATED);
        when(recorder.recordAttempt(ORDER, PaymentProvider.FAKE, "pi_new"))
                .thenReturn(CLOSED_MEANWHILE);
        when(provider.cancel(NUMBER, "pi_new")).thenReturn(ProviderPaymentStatus.CANCELED);

        assertThatThrownBy(() -> service.start(ORDER)).isInstanceOf(PaymentClosedException.class);
        verify(recorder).attemptCanceled("pi_new");
    }

    @Test
    void closedWhileCreating_andTheCustomerPaidAlready_isLeftForTheRefund() {
        given(PaymentFixtures.awaiting());
        when(provider.createAttempt(any())).thenReturn(CREATED);
        when(recorder.recordAttempt(ORDER, PaymentProvider.FAKE, "pi_new"))
                .thenReturn(CLOSED_MEANWHILE);
        when(provider.cancel(NUMBER, "pi_new")).thenReturn(ProviderPaymentStatus.SUCCEEDED);

        assertThatThrownBy(() -> service.start(ORDER)).isInstanceOf(PaymentClosedException.class);
        verify(recorder, never()).attemptCanceled(any());
    }

    @Test
    void closedWhileCreating_andTheProviderIsDown_stillRefused() {
        given(PaymentFixtures.awaiting());
        when(provider.createAttempt(any())).thenReturn(CREATED);
        when(recorder.recordAttempt(ORDER, PaymentProvider.FAKE, "pi_new"))
                .thenReturn(CLOSED_MEANWHILE);
        when(provider.cancel(NUMBER, "pi_new"))
                .thenThrow(new PaymentProviderUnavailableException(NUMBER, null));

        assertThatThrownBy(() -> service.start(ORDER)).isInstanceOf(PaymentClosedException.class);
        verify(recorder, never()).attemptCanceled(any());
    }

    @Test
    void concurrentStart_wroteFirst_recordingIsRetriedOnce() {
        given(PaymentFixtures.awaiting());
        when(provider.createAttempt(any())).thenReturn(CREATED);
        when(recorder.recordAttempt(ORDER, PaymentProvider.FAKE, "pi_new"))
                .thenThrow(new OptimisticLockingFailureException("version"))
                .thenReturn(OPEN);

        assertThat(service.start(ORDER).providerRef()).isEqualTo("pi_new");
        verify(recorder, times(2)).recordAttempt(ORDER, PaymentProvider.FAKE, "pi_new");
    }

    @Test
    void staleRead_providerReturnsACanceledAttempt_retriesWithTheNextPosition() {
        // read 1 saw no attempt; meanwhile attempt 1 was created and canceled by another request
        Payment stale = PaymentFixtures.awaiting();
        Payment fresh = PaymentFixtures.awaiting();
        fresh.recordAttempt(PaymentProvider.FAKE, "pi_dead", NOW);
        fresh.attemptCanceled("pi_dead", NOW);
        when(payments.findByOrderId(ORDER))
                .thenReturn(Optional.of(stale))
                .thenReturn(Optional.of(fresh));
        when(provider.createAttempt(any()))
                .thenReturn(new ProviderAttemptView(PaymentProvider.FAKE, "pi_dead", "pi_dead_s"))
                .thenReturn(CREATED);
        when(recorder.recordAttempt(ORDER, PaymentProvider.FAKE, "pi_dead"))
                .thenReturn(new Recorded(true, false));
        when(recorder.recordAttempt(ORDER, PaymentProvider.FAKE, "pi_new")).thenReturn(OPEN);

        assertThat(service.start(ORDER).clientSecret()).isEqualTo("pi_new_secret");
        verify(provider)
                .createAttempt(
                        new ProviderAttemptRequest(fresh.getId() + "-2", ORDER, NUMBER, AMOUNT));
    }

    @Test
    void staleTwice_givesUp() {
        given(PaymentFixtures.awaiting());
        when(provider.createAttempt(any())).thenReturn(CREATED);
        when(recorder.recordAttempt(ORDER, PaymentProvider.FAKE, "pi_new"))
                .thenReturn(new Recorded(true, false));

        assertThatThrownBy(() -> service.start(ORDER)).isInstanceOf(IllegalStateException.class);
        verify(provider, times(2)).createAttempt(any());
    }

    @Test
    void providerDown_isUnavailable_nothingRecorded() {
        given(PaymentFixtures.awaiting());
        when(provider.createAttempt(any()))
                .thenThrow(new PaymentProviderUnavailableException(NUMBER, null));

        assertThatThrownBy(() -> service.start(ORDER))
                .isInstanceOf(PaymentProviderUnavailableException.class);
        verifyNoInteractions(recorder);
    }

    @Test
    void noPayment_isAnInconsistency() {
        when(payments.findByOrderId(ORDER)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.start(ORDER)).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void view_hidesTheSecretInLogs() {
        assertThat(new PaymentAttemptView("FAKE", "pi_1", "pi_1_secret").toString())
                .doesNotContain("secret");
        assertThat(CREATED.toString()).doesNotContain("secret");
    }
}
