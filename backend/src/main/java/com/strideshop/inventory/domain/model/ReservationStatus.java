package com.strideshop.inventory.domain.model;

public enum ReservationStatus {
    /** Đang giữ hàng, chờ thanh toán. */
    ACTIVE,
    /** Đã thanh toán; hàng đã trừ khỏi tồn kho. */
    COMMITTED,
    /** Hết hạn hoặc bị huỷ; hàng được mở bán lại. */
    RELEASED,
    /** Đã bán rồi đơn bị huỷ: hàng đã nhập lại kho, đúng một lần (ORD-09, M4 plan D-9). */
    RETURNED
}
