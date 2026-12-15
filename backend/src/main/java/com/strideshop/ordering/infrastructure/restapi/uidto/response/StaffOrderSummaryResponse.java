package com.strideshop.ordering.infrastructure.restapi.uidto.response;

import java.time.Instant;

import com.strideshop.common.application.dto.MoneyView;
import com.strideshop.ordering.application.dto.StaffOrderSummaryView;
import com.strideshop.ordering.domain.model.OrderStatus;
import com.strideshop.ordering.domain.model.PaymentMethod;

/** Một đơn trong {@code GET /admin/orders}. */
public record StaffOrderSummaryResponse(
        String orderNumber,
        OrderStatus status,
        PaymentMethod paymentMethod,
        Instant placedAt,
        MoneyView total,
        String email,
        String recipientName,
        int totalQuantity) {

    public static StaffOrderSummaryResponse from(StaffOrderSummaryView view) {
        return new StaffOrderSummaryResponse(
                view.orderNumber(),
                view.status(),
                view.paymentMethod(),
                view.placedAt(),
                view.total(),
                view.email(),
                view.recipientName(),
                view.totalQuantity());
    }
}
