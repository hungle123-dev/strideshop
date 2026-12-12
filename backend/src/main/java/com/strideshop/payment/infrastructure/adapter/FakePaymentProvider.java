package com.strideshop.payment.infrastructure.adapter;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import com.strideshop.payment.application.dto.ProviderAttemptRequest;
import com.strideshop.payment.application.dto.ProviderAttemptView;
import com.strideshop.payment.application.dto.ProviderPaymentStatus;
import com.strideshop.payment.application.port.driven.PaymentProviderPort;
import com.strideshop.payment.domain.model.PaymentProvider;

/**
 * Cổng giả khi không có {@code STRIPE_SECRET_KEY} (local, test, CI; M3 plan D-4). Không gọi mạng,
 * không thu tiền; id suy từ idempotency key nên gọi lại cho cùng lần thử ra cùng kết quả như
 * Stripe.
 *
 * <p>Mọi lần thử đều "chờ khách trả" tới khi bị hủy; test đặt trạng thái khác bằng {@link
 * #setStatus} (khách vừa trả xong, cổng đang xử lý) để thử job hết hạn (ORD-07).
 */
public class FakePaymentProvider implements PaymentProviderPort {

    private final Map<String, ProviderPaymentStatus> statuses = new ConcurrentHashMap<>();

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

    /** Không có tiền thật để hoàn. */
    @Override
    public void refund(String orderNumber, String providerRef) {}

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
