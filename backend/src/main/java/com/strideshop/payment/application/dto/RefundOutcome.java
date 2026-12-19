package com.strideshop.payment.application.dto;

/**
 * Khoản hoàn của một lần thử đang ở đâu tại cổng (REV-08). Cổng nhận yêu cầu chưa có nghĩa là tiền
 * đã về khách: Stripe có thể để khoản hoàn {@code pending} (số dư chưa đủ) rồi mới xong, hoặc báo
 * {@code failed} sau đó. Chỉ {@link #DONE} mới được ghi {@code REFUNDED}.
 */
public enum RefundOutcome {
    /** Tiền đã hoàn xong. */
    DONE,
    /** Cổng đang xử lý: hỏi lại sau, không tạo khoản hoàn mới. */
    PENDING,
    /** Khoản hoàn thất bại và đã thử đủ số lần: cần người đối soát xem. */
    FAILED
}
