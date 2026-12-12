package com.strideshop.payment.application.service;

import java.time.Clock;
import java.time.Instant;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import com.strideshop.payment.application.dto.PaymentClosing;
import com.strideshop.payment.application.port.driven.PaymentRepositoryPort;
import com.strideshop.payment.application.port.driving.ClosePaymentUseCase;
import com.strideshop.payment.domain.model.Payment;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Đơn sắp đóng (hết hạn, bị thay): thanh toán thôi nhận lần thử, trong <b>cùng</b> transaction với
 * việc đóng đơn (ADR-0012). Còn lần thử mở thì từ chối: khách vừa bắt đầu trả sau lần hỏi cổng,
 * tiền còn có thể về (BD-10).
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ClosePaymentService implements ClosePaymentUseCase {

    private final PaymentRepositoryPort payments;
    private final Clock clock;

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public PaymentClosing close(UUID orderId) {
        Payment payment =
                payments.findByOrderId(orderId)
                        .orElseThrow(
                                () -> new IllegalStateException("No payment for order " + orderId));
        switch (payment.getStatus()) {
            case CLOSED:
                return PaymentClosing.CLOSED;
            case PAID:
                // Webhook vừa commit (READ COMMITTED: bên gọi đọc đơn trước lúc đó, payment sau).
                log.info("payment.close.refused order={}: just paid", payment.getOrderNumber());
                return PaymentClosing.PAID;
            case REFUNDED:
                // Hoàn tiền chỉ xảy ra sau khi đơn kết thúc: đơn còn chờ mà gặp nó là lệch dữ liệu.
                throw new IllegalStateException(
                        "Payment of " + payment.getOrderNumber() + " is REFUNDED");
            case AWAITING:
                break;
        }
        if (!payment.canClose()) {
            log.info(
                    "payment.close.refused order={}: an attempt is open", payment.getOrderNumber());
            return PaymentClosing.ATTEMPT_OPEN;
        }
        payment.close(Instant.now(clock));
        payments.save(payment);
        return PaymentClosing.CLOSED;
    }
}
