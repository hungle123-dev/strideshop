package com.strideshop.payment.application.dto;

/** Thanh toán của đơn đang chờ, sau khi hỏi cổng: ordering đóng đơn được chưa (BD-10). */
public enum PaymentSettlement {
    /** Tiền không thể về nữa (không lần thử nào mở): đóng đơn được. */
    CLOSABLE,
    /** Khách đã trả: đơn vừa (hoặc đã) được ghi nhận {@code PAID}, không được đóng. */
    PAID,
    /** Chưa biết (cổng đang xử lý, cổng lỗi, cổng không hủy được): để lần sau. */
    UNDECIDED
}
