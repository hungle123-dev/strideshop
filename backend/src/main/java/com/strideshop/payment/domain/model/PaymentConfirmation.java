package com.strideshop.payment.domain.model;

/** Kết quả của {@link Payment#confirm}: bên gọi còn phải làm gì. */
public enum PaymentConfirmation {
    /** Vừa thành {@code PAID}; {@code PaymentSucceededEvent} đã được ghi nhận. */
    PAID,
    /** Không còn gì để làm: lần thử này đã được ghi nhận, hoặc đã hoàn. */
    ALREADY_CONFIRMED,
    /** Tiền về khi thanh toán đã hết nhận (BD-11): phải hoàn qua cổng rồi ghi {@code refunded}. */
    REFUND_REQUIRED
}
