package com.strideshop.ordering.infrastructure.restapi.uidto.response;

import java.time.Instant;

import com.strideshop.common.application.dto.MoneyView;
import com.strideshop.ordering.application.dto.PaymentIntentView;
import com.strideshop.ordering.application.dto.PlacedOrderView;
import com.strideshop.ordering.domain.model.OrderStatus;
import com.strideshop.ordering.domain.model.PaymentProvider;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * Đơn vừa đặt (docs/06 §4.3). Token xem đơn đi trong cookie, không nằm trong body.
 *
 * @param reservationExpiresAt {@code null} với COD
 * @param payment {@code null} với COD
 */
public record PlacedOrderResponse(
        String orderNumber,
        OrderStatus status,
        MoneyView total,
        @Schema(nullable = true) Instant reservationExpiresAt,
        @Schema(nullable = true) Payment payment) {

    /**
     * Thanh toán thẻ: trình duyệt đưa {@code clientSecret} cho Stripe.js để nhập thẻ.
     *
     * @param provider {@code FAKE} khi server chạy không có key Stripe
     */
    public record Payment(PaymentProvider provider, String clientSecret) {

        static Payment from(PaymentIntentView intent) {
            return intent == null ? null : new Payment(intent.provider(), intent.clientSecret());
        }
    }

    public static PlacedOrderResponse from(PlacedOrderView view) {
        return new PlacedOrderResponse(
                view.orderNumber(),
                view.status(),
                view.total(),
                view.reservationExpiresAt(),
                Payment.from(view.payment()));
    }
}
