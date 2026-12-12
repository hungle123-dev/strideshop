package com.strideshop.ordering.infrastructure.restapi.uidto.response;

import com.strideshop.payment.application.dto.PaymentAttemptView;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * Lần thử trả thẻ cho trình duyệt: {@code clientSecret} đưa cho Stripe.js. Server không lưu secret
 * này, mỗi lần xin lại thì đọc từ cổng.
 *
 * @param provider {@code FAKE} khi server chạy không có key Stripe
 */
public record PaymentIntentResponse(
        @Schema(allowableValues = {"STRIPE", "FAKE"}) String provider, String clientSecret) {

    public static PaymentIntentResponse from(PaymentAttemptView attempt) {
        return new PaymentIntentResponse(attempt.provider(), attempt.clientSecret());
    }
}
