package com.strideshop.ordering.infrastructure.restapi.uidto.response;

import java.time.Instant;
import java.util.List;

import com.strideshop.ordering.application.dto.StaffOrderDetailView;
import com.strideshop.ordering.application.dto.StaffTransition;
import com.strideshop.ordering.domain.model.OrderStatus;

/** {@code GET /admin/orders/{orderNumber}} (WEB-16). */
public record StaffOrderDetailResponse(
        OrderDetailResponse order,
        String trackingNo,
        List<StaffStatusChangeResponse> history,
        List<StaffTransition> nextSteps) {

    public record StaffStatusChangeResponse(
            OrderStatus status, Instant at, boolean byStaff, String note) {}

    public static StaffOrderDetailResponse from(StaffOrderDetailView view) {
        return new StaffOrderDetailResponse(
                OrderDetailResponse.from(view.order()),
                view.trackingNo(),
                view.history().stream()
                        .map(
                                c ->
                                        new StaffStatusChangeResponse(
                                                c.status(), c.at(), c.byStaff(), c.note()))
                        .toList(),
                view.nextSteps());
    }
}
