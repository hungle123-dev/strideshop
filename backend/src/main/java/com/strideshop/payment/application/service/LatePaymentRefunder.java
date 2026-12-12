package com.strideshop.payment.application.service;

import org.springframework.stereotype.Component;

import com.strideshop.payment.application.port.driven.PaymentRepositoryPort;
import com.strideshop.payment.domain.model.Payment;
import com.strideshop.payment.domain.model.PaymentAttempt;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Tiền về cho lần thử khi thanh toán đã hết nhận (BD-11, ADR-0010): hoàn toàn bộ qua cổng rồi mới
 * ghi {@code REFUNDED}. Không mở transaction: lời gọi cổng nằm giữa. Cổng lỗi thì ném lỗi, lần sau
 * (webhook gửi lại) hoàn lại; cổng không hoàn hai lần nhờ idempotency key.
 */
@Slf4j
@Component
@RequiredArgsConstructor
class LatePaymentRefunder {

    private final PaymentRepositoryPort payments;
    private final PaymentProviders providers;
    private final PaymentRecorder recorder;

    void refund(String providerRef) {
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
        providers.forAttempt(attempt).refund(payment.getOrderNumber(), providerRef);
        recorder.refunded(providerRef);
    }
}
