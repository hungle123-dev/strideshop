package com.strideshop.payment.application.service;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.dao.DataAccessException;
import org.springframework.stereotype.Service;

import com.strideshop.payment.application.dto.PaymentAttemptView;
import com.strideshop.payment.application.dto.ProviderAttemptRequest;
import com.strideshop.payment.application.dto.ProviderAttemptView;
import com.strideshop.payment.application.dto.ProviderPaymentStatus;
import com.strideshop.payment.application.port.driven.PaymentProviderPort;
import com.strideshop.payment.application.port.driven.PaymentRepositoryPort;
import com.strideshop.payment.application.port.driving.StartPaymentAttemptUseCase;
import com.strideshop.payment.application.service.PaymentRecorder.Recorded;
import com.strideshop.payment.domain.exception.PaymentClosedException;
import com.strideshop.payment.domain.exception.PaymentProviderUnavailableException;
import com.strideshop.payment.domain.model.Payment;
import com.strideshop.payment.domain.model.PaymentAttempt;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Lần thử trả tiền cho đơn (ORD-05, ADR-0012). Không mở transaction: lời gọi cổng nằm ngoài, chỉ
 * phần ghi lần thử là transaction ngắn ở {@link PaymentRecorder} (G4.06).
 *
 * <ol>
 *   <li>Thanh toán phải còn nhận lần thử.
 *   <li>Còn lần thử mở → đọc lại nó ở cổng (server không lưu {@code clientSecret}); thẻ bị từ chối
 *       thì khách thử lại trên chính lần này (BD-14).
 *   <li>Không còn → nhờ cổng tạo với idempotency key {@code <paymentId>-<thứ tự>}: hai request song
 *       song ra cùng một lần thử. Rồi ghi lần thử.
 *   <li>Lúc ghi mà thanh toán vừa hết nhận (đơn vừa hết hạn, bị thay) → lần thử vẫn được ghi, rồi
 *       hủy ngay ở cổng; hủy không được thì tiền lỡ về được hoàn (BD-11).
 * </ol>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class StartPaymentAttemptService implements StartPaymentAttemptUseCase {

    private final PaymentRepositoryPort payments;
    private final PaymentProviders providers;
    private final PaymentRecorder recorder;

    @Override
    public PaymentAttemptView start(UUID orderId) {
        // Lượt 2 chỉ khi bản thanh toán đọc ở lượt 1 đã cũ: vị trí (và idempotency key) trùng một
        // lần thử request khác đã tạo rồi bị hủy, cổng trả lại đúng lần thử chết đó.
        for (int round = 1; round <= 2; round++) {
            Optional<PaymentAttemptView> started = tryStart(orderId);
            if (started.isPresent()) {
                return started.get();
            }
        }
        throw new IllegalStateException("No open attempt for order " + orderId + " after retry");
    }

    private Optional<PaymentAttemptView> tryStart(UUID orderId) {
        Payment payment =
                payments.findByOrderId(orderId)
                        .orElseThrow(
                                () -> new IllegalStateException("No payment for order " + orderId));
        if (!payment.isAcceptingAttempts()) {
            throw new PaymentClosedException(payment.getOrderNumber());
        }

        List<PaymentAttempt> open = payment.openAttempts();
        if (!open.isEmpty()) {
            PaymentAttempt attempt = open.getFirst();
            return Optional.of(
                    toView(
                            providers
                                    .forAttempt(attempt)
                                    .resumeAttempt(
                                            payment.getOrderNumber(), attempt.getProviderRef())));
        }

        PaymentProviderPort provider = providers.forNewAttempt();
        ProviderAttemptView created =
                provider.createAttempt(
                        new ProviderAttemptRequest(
                                payment.getId() + "-" + payment.nextAttemptPosition(),
                                orderId,
                                payment.getOrderNumber(),
                                payment.getAmount()));
        Recorded recorded = record(orderId, created);
        if (!recorded.accepting()) {
            cancelLateAttempt(provider, payment.getOrderNumber(), created.providerRef());
            throw new PaymentClosedException(payment.getOrderNumber());
        }
        if (!recorded.attemptOpen()) {
            log.info(
                    "payment.attempt.stale order={} ref={}: retrying with a fresh position",
                    payment.getOrderNumber(),
                    created.providerRef());
            return Optional.empty();
        }
        return Optional.of(toView(created));
    }

    /**
     * Một request song song có thể đã ghi đúng lần thử này (cùng idempotency key), hoặc đơn vừa
     * đóng: lần ghi thua optimistic lock, ghi lại một lần trên bản mới.
     */
    private Recorded record(UUID orderId, ProviderAttemptView created) {
        try {
            return recorder.recordAttempt(orderId, created.provider(), created.providerRef());
        } catch (DataAccessException e) {
            log.info(
                    "payment.attempt.record.retry orderId={} ref={}",
                    orderId,
                    created.providerRef());
            return recorder.recordAttempt(orderId, created.provider(), created.providerRef());
        }
    }

    private void cancelLateAttempt(PaymentProviderPort provider, String orderNumber, String ref) {
        try {
            if (provider.cancel(orderNumber, ref) == ProviderPaymentStatus.CANCELED) {
                recorder.attemptCanceled(ref);
            }
        } catch (PaymentProviderUnavailableException e) {
            // Lần thử đã ghi: job đối soát hoặc webhook gặp nó, tiền về thì hoàn (BD-11).
            log.warn("payment.attempt.late.cancel.failed order={} ref={}", orderNumber, ref);
        }
    }

    private static PaymentAttemptView toView(ProviderAttemptView view) {
        return new PaymentAttemptView(
                view.provider().name(), view.providerRef(), view.clientSecret());
    }
}
