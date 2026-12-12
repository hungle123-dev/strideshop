package com.strideshop.payment.domain.model;

/** Trạng thái thanh toán của một đơn (docs/03 §4.2, ADR-0012). */
public enum PaymentStatus {
    /** Đơn đang chờ tiền: nhận lần thử mới. */
    AWAITING,
    /** Một lần thử đã thu được tiền ({@code paidRef}). */
    PAID,
    /** Đơn đã kết thúc khi không còn lần thử nào mở: tiền không thể về nữa (BD-10). */
    CLOSED,
    /** Đã hoàn lần thử đã trả cho đơn (hủy hoặc trả hàng). */
    REFUNDED
}
