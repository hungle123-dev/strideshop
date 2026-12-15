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
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import com.strideshop.payment.application.port.driven.PaymentRepositoryPort;
import com.strideshop.payment.domain.exception.InvalidPaymentTransitionException;
import com.strideshop.payment.domain.model.Payment;

/** ORD-09, M4 plan D-8: the refund is owed in the same transaction that cancels the order. */
class RequestRefundServiceTest {

    private final PaymentRepositoryPort payments = mock(PaymentRepositoryPort.class);
    private final RequestRefundService service =
            new RequestRefundService(payments, Clock.fixed(NOW, ZoneOffset.UTC));

    @Test
    void paidPayment_owesARefund_andIsSaved() {
        Payment payment = PaymentFixtures.withOpenAttempt("pi_1");
        payment.confirm("pi_1", NOW.minusSeconds(60));
        when(payments.findByOrderId(ORDER)).thenReturn(Optional.of(payment));

        service.requestRefund(ORDER);

        assertThat(payment.getRefundRequestedAt()).isEqualTo(NOW);
        verify(payments).save(payment);
    }

    @Test
    void unpaidPayment_isRefused_andNothingIsSaved() {
        when(payments.findByOrderId(ORDER)).thenReturn(Optional.of(PaymentFixtures.awaiting()));

        assertThatThrownBy(() -> service.requestRefund(ORDER))
                .isInstanceOf(InvalidPaymentTransitionException.class);
        verify(payments, never()).save(any());
    }

    @Test
    void noPayment_isAProgrammingError() {
        UUID other = UUID.randomUUID();
        when(payments.findByOrderId(other)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.requestRefund(other))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining(other.toString());
    }

    @Test
    void runsOnlyInsideTheCallersTransaction() throws Exception {
        Transactional tx =
                RequestRefundService.class
                        .getMethod("requestRefund", UUID.class)
                        .getAnnotation(Transactional.class);

        assertThat(tx.propagation()).isEqualTo(Propagation.MANDATORY);
    }
}
