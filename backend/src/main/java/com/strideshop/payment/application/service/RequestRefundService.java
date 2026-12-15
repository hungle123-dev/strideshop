package com.strideshop.payment.application.service;

import java.time.Clock;
import java.time.Instant;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import com.strideshop.payment.application.port.driven.PaymentRepositoryPort;
import com.strideshop.payment.application.port.driving.RequestRefundUseCase;
import com.strideshop.payment.domain.model.Payment;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Ghi nợ hoàn tiền trong transaction huỷ đơn (M4 plan D-8). {@code MANDATORY}: gọi ngoài
 * transaction là lỗi lập trình, vì khi đó đơn có thể không huỷ được mà tiền vẫn bị hoàn.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class RequestRefundService implements RequestRefundUseCase {

    private final PaymentRepositoryPort payments;
    private final Clock clock;

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public void requestRefund(UUID orderId) {
        Payment payment =
                payments.findByOrderId(orderId)
                        .orElseThrow(
                                () -> new IllegalStateException("No payment for order " + orderId));
        payment.requestRefund(Instant.now(clock));
        payments.save(payment);
        log.info("payment.refund.requested order={}", payment.getOrderNumber());
    }
}
