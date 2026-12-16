package com.strideshop.ordering.infrastructure.restapi.uidto;

import java.util.UUID;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import org.apache.commons.lang3.StringUtils;

import com.strideshop.ordering.application.dto.StaffTransition;
import com.strideshop.ordering.application.dto.TransitionOrderCommand;
import com.strideshop.ordering.domain.model.OrderStatus;

/**
 * {@code POST /admin/orders/{orderNumber}/transitions} (ORD-10).
 *
 * @param from trạng thái đang hiện trên màn hình, bắt buộc khi huỷ (WEB-16): đơn đã đi tiếp thì 409
 * @param trackingNo mã vận đơn, bắt buộc khi chuyển sang {@code SHIPPED}
 * @param reason lý do huỷ, bắt buộc khi chuyển sang {@code CANCELLED}
 */
public record TransitionOrderRequest(
        OrderStatus from,
        @NotNull StaffTransition to,
        @Size(max = 64) String trackingNo,
        @Size(max = 500) String reason) {

    @AssertTrue(message = "trackingNo is required to ship an order") boolean isTrackingNoGivenWhenShipping() {
        return to != StaffTransition.SHIPPED || StringUtils.isNotBlank(trackingNo);
    }

    @AssertTrue(message = "reason is required to cancel an order") boolean isReasonGivenWhenCancelling() {
        return to != StaffTransition.CANCELLED || StringUtils.isNotBlank(reason);
    }

    @AssertTrue(message = "from is required to cancel an order") boolean isFromGivenWhenCancelling() {
        return to != StaffTransition.CANCELLED || from != null;
    }

    public TransitionOrderCommand toCommand(String orderNumber, UUID staffId) {
        return new TransitionOrderCommand(orderNumber, from, to, trackingNo, reason, staffId);
    }
}
