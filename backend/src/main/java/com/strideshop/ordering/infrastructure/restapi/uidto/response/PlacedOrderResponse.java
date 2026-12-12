package com.strideshop.ordering.infrastructure.restapi.uidto.response;

import java.time.Instant;

import com.strideshop.common.application.dto.MoneyView;
import com.strideshop.ordering.application.dto.PlacedOrderView;
import com.strideshop.ordering.domain.model.OrderStatus;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * Đơn vừa đặt (docs/06 §4.3). Token xem đơn đi trong cookie, không nằm trong body. Đơn thẻ lấy
 * PaymentIntent bằng {@code POST /checkout/orders/{orderNumber}/payment}: body này được lưu lại để
 * phát lại theo {@code Idempotency-Key}, nên không chứa {@code clientSecret}.
 *
 * @param reservationExpiresAt hạn trả tiền của đơn thẻ; {@code null} với COD
 */
public record PlacedOrderResponse(
        String orderNumber,
        OrderStatus status,
        MoneyView total,
        @Schema(nullable = true) Instant reservationExpiresAt) {

    public static PlacedOrderResponse from(PlacedOrderView view) {
        return new PlacedOrderResponse(
                view.orderNumber(), view.status(), view.total(), view.reservationExpiresAt());
    }
}
