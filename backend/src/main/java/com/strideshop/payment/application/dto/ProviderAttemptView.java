package com.strideshop.payment.application.dto;

import com.strideshop.payment.domain.model.PaymentProvider;

/**
 * Lần thử cổng vừa tạo hoặc đọc lại.
 *
 * @param clientSecret trình duyệt dùng để xác nhận với cổng; không lưu DB
 */
public record ProviderAttemptView(
        PaymentProvider provider, String providerRef, String clientSecret) {

    /** Che {@code clientSecret} khi ghi log. */
    @Override
    public String toString() {
        return "ProviderAttemptView[provider=" + provider + ", providerRef=" + providerRef + "]";
    }
}
