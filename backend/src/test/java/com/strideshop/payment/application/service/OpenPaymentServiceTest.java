package com.strideshop.payment.application.service;

import static com.strideshop.payment.application.service.PaymentFixtures.AMOUNT;
import static com.strideshop.payment.application.service.PaymentFixtures.NOW;
import static com.strideshop.payment.application.service.PaymentFixtures.NUMBER;
import static com.strideshop.payment.application.service.PaymentFixtures.ORDER;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import java.time.Clock;
import java.time.ZoneOffset;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import com.strideshop.payment.application.dto.OpenPaymentCommand;
import com.strideshop.payment.application.port.driven.PaymentRepositoryPort;
import com.strideshop.payment.domain.model.Payment;
import com.strideshop.payment.domain.model.PaymentStatus;

/** ADR-0012: the payment exists from the moment the card order is placed. */
class OpenPaymentServiceTest {

    @Test
    void savesAnAwaitingPayment_forTheOrder() {
        PaymentRepositoryPort payments = mock(PaymentRepositoryPort.class);
        new OpenPaymentService(payments, Clock.fixed(NOW, ZoneOffset.UTC))
                .open(new OpenPaymentCommand(ORDER, NUMBER, AMOUNT));

        ArgumentCaptor<Payment> saved = ArgumentCaptor.forClass(Payment.class);
        verify(payments).save(saved.capture());
        assertThat(saved.getValue().getOrderId()).isEqualTo(ORDER);
        assertThat(saved.getValue().getOrderNumber()).isEqualTo(NUMBER);
        assertThat(saved.getValue().getAmount()).isEqualTo(AMOUNT);
        assertThat(saved.getValue().getStatus()).isEqualTo(PaymentStatus.AWAITING);
        assertThat(saved.getValue().getCreatedAt()).isEqualTo(NOW);
    }
}
