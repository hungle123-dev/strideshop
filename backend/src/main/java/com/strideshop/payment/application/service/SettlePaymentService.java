package com.strideshop.payment.application.service;

import java.util.UUID;

import org.springframework.stereotype.Service;

import com.strideshop.payment.application.dto.PaymentSettlement;
import com.strideshop.payment.application.dto.ProviderPaymentStatus;
import com.strideshop.payment.application.port.driven.PaymentProviderPort;
import com.strideshop.payment.application.port.driven.PaymentRepositoryPort;
import com.strideshop.payment.application.port.driving.SettlePaymentUseCase;
import com.strideshop.payment.domain.exception.PaymentProviderUnavailableException;
import com.strideshop.payment.domain.model.Payment;
import com.strideshop.payment.domain.model.PaymentAttempt;
import com.strideshop.payment.domain.model.PaymentConfirmation;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Hỏi cổng trước khi ordering đóng đơn (BD-09, BD-10, ADR-0010). Không mở transaction: chờ cổng
 * không giữ khóa của ai; mỗi lần ghi là một transaction ngắn ở {@link PaymentRecorder}.
 *
 * <p>Với từng lần thử còn mở: hỏi trạng thái; còn chờ khách thì hủy.
 *
 * <ul>
 *   <li>Cổng xác nhận đã hủy → ghi ngay lần thử {@code CANCELED}. Từ giờ việc đóng đơn biết lần thử
 *       này đã chết; nếu lúc đóng lại thấy lần thử mở thì đó là lần mới, tạo sau lần hỏi này.
 *   <li>Đã thu tiền (webhook chưa tới hoặc mất) → ghi nhận như webhook: {@code PAID}.
 *   <li>Đang xử lý, chưa hủy được, hoặc cổng lỗi → {@code UNDECIDED}, để lần sau.
 * </ul>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SettlePaymentService implements SettlePaymentUseCase {

    private final PaymentRepositoryPort payments;
    private final PaymentProviders providers;
    private final PaymentRecorder recorder;
    private final LatePaymentRefunder refunder;

    @Override
    public PaymentSettlement settle(UUID orderId) {
        Payment payment =
                payments.findByOrderId(orderId)
                        .orElseThrow(
                                () -> new IllegalStateException("No payment for order " + orderId));
        switch (payment.getStatus()) {
            case CLOSED:
                return PaymentSettlement.CLOSABLE;
            case PAID:
                return PaymentSettlement.PAID;
            case REFUNDED:
                // Đơn đã trả rồi được hoàn mà vẫn chờ tiền: không nên xảy ra, đừng tự đóng.
                log.warn("payment.settle.inconsistent order={}", payment.getOrderNumber());
                return PaymentSettlement.UNDECIDED;
            case AWAITING:
                break;
        }

        boolean undecided = false;
        for (PaymentAttempt attempt : payment.openAttempts()) {
            PaymentSettlement result = settle(payment.getOrderNumber(), attempt);
            if (result == PaymentSettlement.PAID) {
                return result;
            }
            undecided |= result == PaymentSettlement.UNDECIDED;
        }
        return undecided ? PaymentSettlement.UNDECIDED : PaymentSettlement.CLOSABLE;
    }

    private PaymentSettlement settle(String orderNumber, PaymentAttempt attempt) {
        String ref = attempt.getProviderRef();
        if (!providers.serves(attempt)) {
            // Server đã đổi cổng (ví dụ dữ liệu FAKE rồi bật key Stripe): không ai trả lời được
            // lần thử này. Không đóng, không ném: để người đối soát xem, các đơn khác vẫn chạy.
            log.error(
                    "payment.settle.provider-mismatch order={} ref={} provider={}",
                    orderNumber,
                    ref,
                    attempt.getProvider());
            return PaymentSettlement.UNDECIDED;
        }
        ProviderPaymentStatus status;
        try {
            PaymentProviderPort provider = providers.forAttempt(attempt);
            status = provider.status(orderNumber, ref);
            if (status == ProviderPaymentStatus.OPEN) {
                status = provider.cancel(orderNumber, ref);
            }
        } catch (PaymentProviderUnavailableException e) {
            log.info(
                    "payment.settle.later order={} ref={}: provider unavailable", orderNumber, ref);
            return PaymentSettlement.UNDECIDED;
        }

        return switch (status) {
            case CANCELED -> {
                recorder.attemptCanceled(ref);
                yield PaymentSettlement.CLOSABLE;
            }
            case SUCCEEDED -> {
                if (recorder.confirm(ref, null).confirmation()
                        == PaymentConfirmation.REFUND_REQUIRED) {
                    // Thanh toán vừa hết nhận giữa lúc hỏi và lúc ghi: tiền này phải hoàn.
                    refunder.refund(ref);
                    yield PaymentSettlement.CLOSABLE;
                }
                yield PaymentSettlement.PAID;
            }
            case PROCESSING, OPEN -> {
                log.info(
                        "payment.settle.later order={} ref={} status={}", orderNumber, ref, status);
                yield PaymentSettlement.UNDECIDED;
            }
        };
    }
}
