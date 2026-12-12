package com.strideshop.payment.application.service;

import java.time.Clock;
import java.time.Instant;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.strideshop.payment.application.dto.OpenPaymentCommand;
import com.strideshop.payment.application.port.driven.PaymentRepositoryPort;
import com.strideshop.payment.application.port.driving.OpenPaymentUseCase;
import com.strideshop.payment.domain.model.Payment;

import lombok.RequiredArgsConstructor;

/**
 * Thanh toán có từ lúc đặt đơn (ADR-0012), trong transaction đặt đơn của ordering: đơn rollback thì
 * thanh toán cũng không còn; đơn bị đóng thì thanh toán đóng theo, lần thử tới sau bị từ chối.
 */
@Service
@RequiredArgsConstructor
public class OpenPaymentService implements OpenPaymentUseCase {

    private final PaymentRepositoryPort payments;
    private final Clock clock;

    @Override
    @Transactional
    public void open(OpenPaymentCommand command) {
        payments.save(
                Payment.open(
                        command.orderId(),
                        command.orderNumber(),
                        command.amount(),
                        Instant.now(clock)));
    }
}
