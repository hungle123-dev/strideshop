package com.strideshop.payment.application.service;

import static com.strideshop.payment.application.service.PaymentFixtures.NOW;
import static com.strideshop.payment.application.service.PaymentFixtures.ORDER;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.ZoneOffset;
import java.util.Optional;

import org.junit.jupiter.api.Test;

import com.strideshop.payment.application.dto.PaymentClosing;
import com.strideshop.payment.application.port.driven.PaymentRepositoryPort;
import com.strideshop.payment.domain.model.Payment;
import com.strideshop.payment.domain.model.PaymentStatus;

/** ADR-0012, BD-10: the payment closes with the order, only when no attempt is open. */
class ClosePaymentServiceTest {

    private final PaymentRepositoryPort payments = mock(PaymentRepositoryPort.class);
    private final ClosePaymentService service =
            new ClosePaymentService(payments, Clock.fixed(NOW, ZoneOffset.UTC));

    private Payment given(Payment payment) {
        when(payments.findByOrderId(ORDER)).thenReturn(Optional.of(payment));
        return payment;
    }

    @Test
    void noOpenAttempt_closes() {
        Payment payment = given(PaymentFixtures.withOpenAttempt("pi_1"));
        payment.attemptCanceled("pi_1", NOW);

        assertThat(service.close(ORDER)).isEqualTo(PaymentClosing.CLOSED);

        assertThat(payment.getStatus()).isEqualTo(PaymentStatus.CLOSED);
        assertThat(payment.getUpdatedAt()).isEqualTo(NOW);
        verify(payments).save(payment);
    }

    @Test
    void openAttempt_refuses_moneyCanStillArrive() {
        Payment payment = given(PaymentFixtures.withOpenAttempt("pi_new"));

        assertThat(service.close(ORDER)).isEqualTo(PaymentClosing.ATTEMPT_OPEN);

        assertThat(payment.getStatus()).isEqualTo(PaymentStatus.AWAITING);
        verify(payments, never()).save(any());
    }

    @Test
    void alreadyClosed_isFine() {
        Payment payment = PaymentFixtures.awaiting();
        payment.close(NOW);
        given(payment);

        assertThat(service.close(ORDER)).isEqualTo(PaymentClosing.CLOSED);
        verify(payments, never()).save(any());
    }

    @Test
    void paidJustNow_isReported_notClosed() {
        // the webhook committed between the caller reading its order and this read
        Payment payment = given(PaymentFixtures.withOpenAttempt("pi_1"));
        payment.confirm("pi_1", NOW);

        assertThat(service.close(ORDER)).isEqualTo(PaymentClosing.PAID);
        assertThat(payment.getStatus()).isEqualTo(PaymentStatus.PAID);
        verify(payments, never()).save(any());
    }

    @Test
    void refunded_whileTheOrderStillWaits_isAnInconsistency_notGuessed() {
        Payment payment = given(PaymentFixtures.withOpenAttempt("pi_1"));
        payment.confirm("pi_1", NOW);
        payment.refunded("pi_1", NOW);

        assertThatThrownBy(() -> service.close(ORDER))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("REFUNDED");
    }

    @Test
    void noPayment_isAnInconsistency() {
        when(payments.findByOrderId(ORDER)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.close(ORDER)).isInstanceOf(IllegalStateException.class);
    }
}
