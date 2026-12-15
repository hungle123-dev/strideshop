package com.strideshop.payment.application.port.driving;

/**
 * Job thử lại các khoản hoàn còn nợ (ORD-09, M4 plan D-8): lần hoàn ngay sau khi huỷ đơn bị lỗi,
 * hoặc server tắt giữa lúc commit và lúc gọi cổng.
 */
public interface RetryPendingRefundsUseCase {

    /** Kết quả một lượt: bao nhiêu khoản hoàn xong, bao nhiêu còn lỗi (lượt sau thử lại). */
    record RefundRun(int refunded, int failed) {}

    RefundRun retryPending(int limit);
}
