package com.strideshop.ordering.application.dto;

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
    CANCELLED
}
