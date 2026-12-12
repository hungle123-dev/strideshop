package com.strideshop.ordering.infrastructure.restapi.uidto.response;

import com.strideshop.ordering.application.dto.PaymentIntentView;
import com.strideshop.ordering.domain.model.PaymentProvider;

/**
 * PaymentIntent cho trình duyệt nhập thẻ: {@code clientSecret} đưa cho Stripe.js. Server không lưu
 * secret này, mỗi lần xin lại thì đọc từ cổng.
 *
 * @param provider {@code FAKE} khi server chạy không có key Stripe
 */
public record PaymentIntentResponse(PaymentProvider provider, String clientSecret) {

    public static PaymentIntentResponse from(PaymentIntentView intent) {
        return new PaymentIntentResponse(intent.provider(), intent.clientSecret());
    }
}
