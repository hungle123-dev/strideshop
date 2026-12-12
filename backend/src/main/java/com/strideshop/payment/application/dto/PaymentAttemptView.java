package com.strideshop.payment.application.dto;

/**
 * Lần thử trả tiền để trình duyệt hoàn tất ở cổng.
 *
 * @param provider tên cổng ({@code STRIPE}, {@code FAKE}); chuỗi để module khác không phải biết
 *     kiểu trong {@code payment.domain}
 * @param providerRef id lần thử ở cổng
 * @param clientSecret trình duyệt dùng để xác nhận với cổng (Stripe.js); không lưu DB
 */
public record PaymentAttemptView(String provider, String providerRef, String clientSecret) {

    /** Che {@code clientSecret} khi ghi log. */
    @Override
    public String toString() {
        return "PaymentAttemptView[provider=" + provider + ", providerRef=" + providerRef + "]";
    }
}
