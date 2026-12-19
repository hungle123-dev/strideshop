package com.strideshop.payment.infrastructure.adapter;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import com.strideshop.payment.application.dto.ProviderAttemptRequest;
import com.strideshop.payment.application.dto.ProviderAttemptView;
import com.strideshop.payment.application.dto.ProviderPaymentStatus;
import com.strideshop.payment.application.dto.RefundOutcome;
import com.strideshop.payment.application.port.driven.PaymentProviderPort;
import com.strideshop.payment.domain.exception.PaymentProviderUnavailableException;
import com.strideshop.payment.domain.model.PaymentProvider;

/**
 * Cổng giả khi không có {@code STRIPE_SECRET_KEY} (local, test, CI; M3 plan D-4). Không gọi mạng,
 * không thu tiền; id suy từ idempotency key nên gọi lại cho cùng lần thử ra cùng kết quả như
 * Stripe.
 *
 * <p>Mọi lần thử đều "chờ khách trả" tới khi bị hủy; test đặt trạng thái khác bằng {@link
 * #setStatus} (khách vừa trả xong, cổng đang xử lý) để thử job hết hạn (ORD-07), và làm hoàn tiền
 * lỗi bằng {@link #failRefunds} để thử job hoàn tiền (ORD-09).
 */
public class FakePaymentProvider implements PaymentProviderPort {

    private final Map<String, ProviderPaymentStatus> statuses = new ConcurrentHashMap<>();
    private final Map<String, Integer> refunds = new ConcurrentHashMap<>();
    private volatile boolean refundsFail;
    private volatile RefundOutcome refundOutcome = RefundOutcome.DONE;

    @Override
    public PaymentProvider provider() {
        return PaymentProvider.FAKE;
    }

    @Override
    public ProviderAttemptView createAttempt(ProviderAttemptRequest request) {
        return view("pi_fake_" + request.idempotencyKey().replaceAll("[^A-Za-z0-9]", ""));
    }

    @Override
    public ProviderAttemptView resumeAttempt(String orderNumber, String providerRef) {
        return view(providerRef);
    }

    /**
     * Không có tiền thật để hoàn; chỉ đếm số lần được gọi. Stripe gặp lại {@code refund-<ref>} thì
     * trả khoản hoàn cũ; ở đây đếm cả lần gọi lại để test thấy server gọi cổng mấy lần.
     */
    @Override
    public RefundOutcome refund(String orderNumber, String providerRef) {
        if (refundsFail) {
            throw new PaymentProviderUnavailableException(
                    orderNumber, new IllegalStateException("fake provider: refunds failing"));
        }
        refunds.merge(providerRef, 1, Integer::sum);
        return refundOutcome;
    }

    /** Cho test: cổng báo khoản hoàn tới đâu từ giờ (mặc định {@code DONE}). */
    public void setRefundOutcome(RefundOutcome outcome) {
        this.refundOutcome = outcome;
    }

    /** Số lần server đã nhờ hoàn tiền cho lần thử này (không tính lần lỗi). */
    public int refundsOf(String providerRef) {
        return refunds.getOrDefault(providerRef, 0);
    }

    /** Cho test: từ giờ mọi lần hoàn tiền lỗi như khi Stripe không trả lời ({@code true}). */
    public void failRefunds(boolean fail) {
        this.refundsFail = fail;
    }

    @Override
    public ProviderPaymentStatus status(String orderNumber, String providerRef) {
        return statuses.getOrDefault(providerRef, ProviderPaymentStatus.OPEN);
    }

    /** Như Stripe: chỉ hủy được khi chưa thu tiền và cổng không đang xử lý. */
    @Override
    public ProviderPaymentStatus cancel(String orderNumber, String providerRef) {
        return statuses.compute(
                providerRef,
                (ref, current) ->
                        current == null || current == ProviderPaymentStatus.OPEN
                                ? ProviderPaymentStatus.CANCELED
                                : current);
    }

    /** Cho test và chạy local: cổng giả báo {@code status} cho lần thử này từ giờ. */
    public void setStatus(String providerRef, ProviderPaymentStatus status) {
        statuses.put(providerRef, status);
    }

    private static ProviderAttemptView view(String ref) {
        return new ProviderAttemptView(PaymentProvider.FAKE, ref, ref + "_secret_fake");
    }
}
