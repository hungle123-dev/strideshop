package com.strideshop.payment.application.dto;

/** Kết quả xin đóng thanh toán của một đơn sắp kết thúc ({@code ClosePaymentUseCase}). */
public enum PaymentClosing {
    /** Đã đóng (hoặc đóng từ trước): tiền không thể về nữa, đóng đơn được. */
    CLOSED,
    /** Còn lần thử mở (khách vừa bắt đầu trả sau lần hỏi cổng): chưa đóng được, lần sau thử lại. */
    ATTEMPT_OPEN,
    /**
     * Đã trả: webhook vừa commit giữa lúc bên gọi đọc đơn và lúc đóng. Đơn cũng đã {@code PAID}
     * trong cùng transaction đó, bản đơn bên gọi đang cầm đã cũ.
     */
    PAID
}
