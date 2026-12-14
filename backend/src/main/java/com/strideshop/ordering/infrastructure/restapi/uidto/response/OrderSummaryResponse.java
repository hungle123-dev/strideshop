package com.strideshop.ordering.infrastructure.restapi.uidto.response;

import java.time.Instant;

import com.strideshop.common.application.dto.MoneyView;
import com.strideshop.ordering.application.dto.OrderSummaryView;
import com.strideshop.ordering.domain.model.OrderStatus;
import com.strideshop.ordering.domain.model.PaymentMethod;

/** Một đơn trong {@code GET /orders}; tên và ảnh là của dòng hàng đầu tiên. */
public record OrderSummaryResponse(
        String orderNumber,
        OrderStatus status,
        PaymentMethod paymentMethod,
        Instant placedAt,
        MoneyView total,
        String productName,
        String imageUrl,
        int totalQuantity) {

    public static OrderSummaryResponse from(OrderSummaryView view) {
        return new OrderSummaryResponse(
                view.orderNumber(),
                view.status(),
                view.paymentMethod(),
                view.placedAt(),
                view.total(),
                view.productName(),
                view.imageUrl(),
                view.totalQuantity());
    }
}
