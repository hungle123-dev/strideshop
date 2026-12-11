package com.strideshop.inventory.domain.model;

public enum ReservationStatus {
    /** Đang giữ hàng, chờ thanh toán. */
    ACTIVE,
    /** Đã thanh toán; hàng đã trừ khỏi tồn kho. */
    COMMITTED,
    /** Hết hạn hoặc bị huỷ; hàng được mở bán lại. */
    RELEASED
}
