package com.strideshop.payment.application.port.driving;

/**
 * Job thử lại các khoản hoàn còn nợ (ORD-09, M4 plan D-8): lần hoàn ngay sau khi huỷ đơn bị lỗi,
 * hoặc server tắt giữa lúc commit và lúc gọi cổng.
 */
public interface RetryPendingRefundsUseCase {

    /**
     * Kết quả một lượt: bao nhiêu khoản hoàn xong, bao nhiêu cổng còn đang xử lý, bao nhiêu lỗi.
     * Hai loại sau lượt sau gặp lại. Tính cả nợ của đơn đã hủy lẫn tiền về muộn (REV-08).
     */
    record RefundRun(int refunded, int pending, int failed) {}

    RefundRun retryPending(int limit);
}
