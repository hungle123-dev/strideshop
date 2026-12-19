package com.strideshop.payment.application.service;

import static com.strideshop.payment.application.service.PaymentFixtures.NOW;
import static com.strideshop.payment.application.service.PaymentFixtures.ORDER;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import com.strideshop.common.domain.event.DomainEvent;
import com.strideshop.common.domain.event.DomainEventPublisher;
import com.strideshop.payment.application.dto.ProviderEventCommand;
import com.strideshop.payment.application.port.driven.LateRefundsPort;
import com.strideshop.payment.application.port.driven.PaymentRepositoryPort;
import com.strideshop.payment.application.port.driven.ProcessedProviderEventPort;
import com.strideshop.payment.application.service.PaymentRecorder.Recorded;
import com.strideshop.payment.domain.event.PaymentSucceededEvent;
import com.strideshop.payment.domain.model.AttemptStatus;
import com.strideshop.payment.domain.model.Payment;
import com.strideshop.payment.domain.model.PaymentConfirmation;
import com.strideshop.payment.domain.model.PaymentProvider;
import com.strideshop.payment.domain.model.PaymentStatus;

/** ORD-06, ADR-0012: what the payment module writes, and when it writes nothing. */
class PaymentRecorderTest {

    private static final String REF = "pi_3Paid";
    private static final ProviderEventCommand EVENT =
            new ProviderEventCommand(
                    "evt_1",
                    "payment_intent.succeeded",
                    ProviderEventCommand.Kind.SUCCEEDED,
                    REF,
                    null);

    private final PaymentRepositoryPort payments = mock(PaymentRepositoryPort.class);
    private final ProcessedProviderEventPort processed = mock(ProcessedProviderEventPort.class);
    private final DomainEventPublisher events = mock(DomainEventPublisher.class);
    private final LateRefundsPort lateRefunds = mock(LateRefundsPort.class);
    private final PaymentRecorder recorder =
            new PaymentRecorder(
                    payments, processed, lateRefunds, events, Clock.fixed(NOW, ZoneOffset.UTC));

    private Payment givenByRef(Payment payment) {
        when(payments.findByProviderRef(REF)).thenReturn(Optional.of(payment));
        return payment;
    }

    @Nested
    class Confirm {

        @Test
        void firstDelivery_paysAndPublishes_forOrderingInTheSameTransaction() {
            Payment payment = givenByRef(PaymentFixtures.withOpenAttempt(REF));
            when(processed.markProcessed("evt_1", "payment_intent.succeeded", NOW))
                    .thenReturn(true);

            PaymentConfirmation result = recorder.confirm(REF, EVENT);

            assertThat(result).isEqualTo(PaymentConfirmation.PAID);
            assertThat(payment.getStatus()).isEqualTo(PaymentStatus.PAID);
            verify(payments).save(payment);
            @SuppressWarnings("unchecked")
            ArgumentCaptor<List<DomainEvent>> published = ArgumentCaptor.forClass(List.class);
            verify(events).publishAll(published.capture());
            assertThat(published.getValue())
                    .singleElement()
                    .isInstanceOfSatisfying(
                            PaymentSucceededEvent.class,
                            event -> {
                                assertThat(event.orderId()).isEqualTo(ORDER);
                                assertThat(event.providerRef()).isEqualTo(REF);
                            });
        }

        @Test
        void duplicateDelivery_writesNothing() {
            Payment payment = givenByRef(PaymentFixtures.withOpenAttempt(REF));
            when(processed.markProcessed(anyString(), anyString(), any())).thenReturn(false);

            assertThat(recorder.confirm(REF, EVENT))
                    .isEqualTo(PaymentConfirmation.ALREADY_CONFIRMED);
            assertThat(payment.getStatus()).isEqualTo(PaymentStatus.AWAITING);
            verify(payments, never()).save(any());
            verifyNoInteractions(events);
        }

        @Test
        void polled_needsNoDedupeRow() {
            Payment payment = givenByRef(PaymentFixtures.withOpenAttempt(REF));

            assertThat(recorder.confirm(REF, null)).isEqualTo(PaymentConfirmation.PAID);
            assertThat(payment.getStatus()).isEqualTo(PaymentStatus.PAID);
            verifyNoInteractions(processed);
        }

        @Test
        void alreadyPaidByAPoll_webhookComesLater_writesNothing() {
            Payment payment = givenByRef(PaymentFixtures.withOpenAttempt(REF));
            payment.confirm(REF, NOW);
            payment.pullDomainEvents();

            assertThat(recorder.confirm(REF, EVENT))
                    .isEqualTo(PaymentConfirmation.ALREADY_CONFIRMED);
            verifyNoInteractions(processed);
            verify(payments, never()).save(any());
        }

        @Test
        void paymentClosed_noDedupeRow_soARetryStillReachesTheRefund() {
            Payment payment = PaymentFixtures.awaiting();
            payment.close(NOW);
            payment.recordAttempt(PaymentProvider.FAKE, REF, NOW);
            givenByRef(payment);

            assertThat(recorder.confirm(REF, EVENT)).isEqualTo(PaymentConfirmation.REFUND_REQUIRED);
            verifyNoInteractions(processed);
            verify(payments).save(payment);
            // REV-08: the debt is written with the money, the job finds it if the refund fails
            verify(lateRefunds).owe(REF, NOW);
        }

        @Test
        void unknownAttempt_isAnError_soTheProviderRetries() {
            when(payments.findByProviderRef(REF)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> recorder.confirm(REF, EVENT))
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining(REF);
            verifyNoInteractions(processed, events);
        }
    }

    @Test
    void recordAttempt_savesIt_andSaysWhetherItIsStillAccepted() {
        Payment payment = PaymentFixtures.awaiting();
        when(payments.findByOrderId(ORDER)).thenReturn(Optional.of(payment));

        assertThat(recorder.recordAttempt(ORDER, PaymentProvider.FAKE, REF))
                .isEqualTo(new Recorded(true, true));

        assertThat(payment.findAttempt(REF)).isPresent();
        verify(payments).save(payment);
    }

    @Test
    void recordAttempt_onAClosedPayment_isKept_butNotAccepted() {
        Payment payment = PaymentFixtures.awaiting();
        payment.close(NOW);
        when(payments.findByOrderId(ORDER)).thenReturn(Optional.of(payment));

        assertThat(recorder.recordAttempt(ORDER, PaymentProvider.FAKE, REF))
                .isEqualTo(new Recorded(false, true));
        assertThat(payment.findAttempt(REF)).isPresent();
        verify(payments).save(payment);
    }

    @Test
    void recordAttempt_sameRefAsAnEndedAttempt_saysItIsNotOpen() {
        // the provider handed back an attempt already recorded and canceled (stale position)
        Payment payment = PaymentFixtures.withOpenAttempt(REF);
        payment.attemptCanceled(REF, NOW);
        when(payments.findByOrderId(ORDER)).thenReturn(Optional.of(payment));

        assertThat(recorder.recordAttempt(ORDER, PaymentProvider.FAKE, REF))
                .isEqualTo(new Recorded(true, false));
        assertThat(payment.getAttempts()).hasSize(1);
    }

    @Test
    void recordAttempt_withoutPayment_isAnError() {
        when(payments.findByOrderId(ORDER)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> recorder.recordAttempt(ORDER, PaymentProvider.FAKE, REF))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void attemptCanceled_isSaved() {
        Payment payment = givenByRef(PaymentFixtures.withOpenAttempt(REF));

        recorder.attemptCanceled(REF);

        assertThat(payment.findAttempt(REF).orElseThrow().getStatus())
                .isEqualTo(AttemptStatus.CANCELED);
        verify(payments).save(payment);
    }

    @Test
    void refunded_isSavedOnce() {
        Payment payment = givenByRef(PaymentFixtures.withOpenAttempt(REF));
        payment.confirm(REF, NOW);

        recorder.refunded(REF);
        recorder.refunded(REF);

        assertThat(payment.getStatus()).isEqualTo(PaymentStatus.REFUNDED);
        verify(payments).save(payment);
        verify(lateRefunds, times(2)).settle(REF);
    }
}
