package com.strideshop.payment.application.service;

import static com.strideshop.payment.application.service.PaymentFixtures.NOW;
import static com.strideshop.payment.application.service.PaymentFixtures.ORDER;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.Optional;

import org.junit.jupiter.api.Test;

import com.strideshop.payment.application.dto.RefundStatus;
import com.strideshop.payment.application.port.driven.PaymentRepositoryPort;
import com.strideshop.payment.domain.model.Payment;

/** ORD-09: what the customer sees about the money of a cancelled order. */
class GetRefundStatusServiceTest {

    private final PaymentRepositoryPort payments = mock(PaymentRepositoryPort.class);
    private final GetRefundStatusService service = new GetRefundStatusService(payments);

    @Test
    void noOnlinePayment_hasNothingToRefund() {
        when(payments.findByOrderId(ORDER)).thenReturn(Optional.empty());

        assertThat(service.refundStatus(ORDER)).isEqualTo(RefundStatus.NONE);
    }

    @Test
    void followsThePayment_fromPaid_toOwed_toRefunded() {
        Payment payment = PaymentFixtures.withOpenAttempt("pi_1");
        when(payments.findByOrderId(ORDER)).thenReturn(Optional.of(payment));
        assertThat(service.refundStatus(ORDER)).isEqualTo(RefundStatus.NONE);

        payment.confirm("pi_1", NOW);
        assertThat(service.refundStatus(ORDER)).isEqualTo(RefundStatus.NONE);

        payment.requestRefund(NOW);
        assertThat(service.refundStatus(ORDER)).isEqualTo(RefundStatus.PENDING);

        payment.refunded("pi_1", NOW);
        assertThat(service.refundStatus(ORDER)).isEqualTo(RefundStatus.REFUNDED);
    }
}
