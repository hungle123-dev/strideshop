package com.strideshop.ordering.application.dto;

import com.strideshop.ordering.domain.model.PaymentProvider;

/**
 * PaymentIntent cổng vừa tạo.
 *
 * @param providerRef id PaymentIntent, lưu ở {@code ordering.payment}
 * @param clientSecret trình duyệt dùng để xác nhận thẻ với Stripe.js; không lưu DB
 */
public record PaymentIntentView(PaymentProvider provider, String providerRef, String clientSecret) {

    /** Che {@code clientSecret} khi ghi log. */
    @Override
    public String toString() {
        return "PaymentIntentView[provider=" + provider + ", providerRef=" + providerRef + "]";
    }
}
