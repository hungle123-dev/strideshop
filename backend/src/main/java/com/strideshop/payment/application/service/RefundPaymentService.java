package com.strideshop.payment.application.service;

import java.util.UUID;

import org.springframework.stereotype.Service;

import com.strideshop.payment.application.dto.RefundOutcome;
import com.strideshop.payment.application.port.driven.PaymentRepositoryPort;
import com.strideshop.payment.application.port.driving.RefundPaymentUseCase;
import com.strideshop.payment.domain.model.Payment;
import com.strideshop.payment.domain.model.PaymentAttempt;
import com.strideshop.payment.domain.model.PaymentStatus;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Trả nợ hoàn tiền (ADR-0013). Không mở transaction: đọc, gọi cổng, cổng báo đã hoàn xong mới ghi
 * {@code REFUNDED} trong một transaction ngắn ở {@link PaymentRecorder}, như {@link
 * LatePaymentRefunder}. Khoản hoàn còn đang xử lý ở cổng thì để nguyên nợ (REV-08).
 *
 * <p>Hai lần chạy chồng nhau (lần hoàn ngay sau khi huỷ và job) cùng gọi cổng với cùng {@code
 * refund-<providerRef>}: cổng trả lại cùng một khoản hoàn, không hoàn hai lần. Lần ghi sau thấy lần
 * thử đã {@code REFUNDED} và thôi.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class RefundPaymentService implements RefundPaymentUseCase {

    private final PaymentRepositoryPort payments;
    private final PaymentProviders providers;
    private final PaymentRecorder recorder;

    @Override
    public boolean refund(UUID orderId) {
        Payment payment =
                payments.findByOrderId(orderId)
                        .orElseThrow(
                                () -> new IllegalStateException("No payment for order " + orderId));
        if (!payment.isRefundPending()) {
            return payment.getStatus() == PaymentStatus.REFUNDED;
        }
        String paidRef = payment.getPaidRef();
        PaymentAttempt attempt = payment.findAttempt(paidRef).orElseThrow();
        RefundOutcome outcome =
                providers.forAttempt(attempt).refund(payment.getOrderNumber(), paidRef);
        if (outcome != RefundOutcome.DONE) {
            // Còn nợ (refund_requested_at giữ nguyên): job hỏi lại cổng lượt sau.
            log.info(
                    "payment.refund.not-done order={} ref={} outcome={}",
                    payment.getOrderNumber(),
                    paidRef,
                    outcome);
            return false;
        }
        recorder.refunded(paidRef);
        return true;
    }
}
