package com.strideshop.ordering.application.dto;

import java.util.Arrays;
import java.util.List;

import com.strideshop.ordering.domain.model.OrderStatus;

/**
 * Trạng thái staff được đưa đơn tới qua API (ORD-10). Các trạng thái khác do hệ thống (đã trả, hết
 * hạn) hay khách (trả hàng, M5) tạo ra, nên API không nhận.
 */
public enum StaffTransition {
    /** Bắt đầu nhặt hàng, đóng gói. */
    PROCESSING,
    /** Đã giao cho đơn vị vận chuyển; cần mã vận đơn. */
    SHIPPED,
    DELIVERED,
    /**
     * Huỷ (FR-ORD-09): đơn chưa xử lý, đơn đang xử lý, hoặc đơn giao thất bại mà hàng <b>đã về tới
     * kho</b> (BD-17). Hàng về kho, đơn đã thu tiền thì hoàn tiền. Cần lý do.
     */
    CANCELLED;

    /**
     * Staff đưa đơn {@code current} đi đâu được. Đơn còn chờ tiền: không đâu cả, vì tiền có thể
     * đang về (xem {@code TransitionOrderService}).
     */
    public static List<StaffTransition> availableFrom(OrderStatus current) {
        if (current == OrderStatus.PENDING_PAYMENT) {
            return List.of();
        }
        return Arrays.stream(values())
                .filter(step -> current.canTransitionTo(OrderStatus.valueOf(step.name())))
                .toList();
    }
}
