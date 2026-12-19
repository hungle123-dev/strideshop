package com.strideshop.payment.application.service;

import java.util.Locale;

import org.springframework.stereotype.Component;

import com.strideshop.payment.application.dto.RefundOutcome;
import com.strideshop.payment.application.port.driven.PaymentRepositoryPort;
import com.strideshop.payment.domain.model.Payment;
import com.strideshop.payment.domain.model.PaymentAttempt;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Tiền về cho lần thử khi thanh toán đã hết nhận (BD-11, ADR-0010): hoàn toàn bộ qua cổng, cổng báo
 * xong mới ghi {@code REFUNDED} (REV-08). Không mở transaction: lời gọi cổng nằm giữa. Nợ hoàn đã
 * ghi ở {@link PaymentRecorder#confirm}, nên cổng lỗi hay khoản hoàn còn đang xử lý thì job hoàn
 * tiền gọi lại sau; cổng không hoàn hai lần cho cùng lần thử.
 */
@Slf4j
@Component
@RequiredArgsConstructor
class LatePaymentRefunder {

    private final PaymentRepositoryPort payments;
    private final PaymentProviders providers;
    private final PaymentRecorder recorder;

    /**
     * @return {@code true} nếu tiền đã hoàn xong
     */
    boolean refund(String providerRef) {
        Payment payment =
                payments.findByProviderRef(providerRef)
                        .orElseThrow(
                                () ->
                                        new IllegalStateException(
                                                "No payment attempt " + providerRef));
        PaymentAttempt attempt = payment.findAttempt(providerRef).orElseThrow();
        log.warn(
                "payment.late order={} ref={}: payment no longer accepted, refunding in full",
                payment.getOrderNumber(),
                providerRef);
        RefundOutcome outcome =
                providers.forAttempt(attempt).refund(payment.getOrderNumber(), providerRef);
        if (outcome != RefundOutcome.DONE) {
            log.warn(
                    "payment.late.refund.{} order={} ref={}: still owed",
                    outcome.name().toLowerCase(Locale.ROOT),
                    payment.getOrderNumber(),
                    providerRef);
            return false;
        }
        recorder.refunded(providerRef);
        return true;
    }
}
