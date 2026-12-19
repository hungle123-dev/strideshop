package com.strideshop.payment.application.port.driving;

import java.time.Duration;

/**
 * Job thử lại các khoản hoàn còn nợ (ORD-09, M4 plan D-8): lần hoàn ngay sau khi huỷ đơn bị lỗi,
 * hoặc server tắt giữa lúc commit và lúc gọi cổng.
 */
public interface RetryPendingRefundsUseCase {

    /**
     * Kết quả một lượt: bao nhiêu khoản hoàn xong, bao nhiêu cổng còn đang xử lý, bao nhiêu lỗi.
     * Hai loại sau được hẹn thử lại, chờ lâu dần (PAY-01). Tính cả nợ của đơn đã hủy lẫn tiền về
     * muộn (REV-08).
     */
    record RefundRun(int refunded, int pending, int failed) {}

    /**
     * Một lượt dừng sau chừng này, phần còn lại để lượt sau (PAY-01, TD-15). Job giữ khóa tối đa 5
     * phút: 4 phút cộng một lời gọi cổng chậm nhất ({@code PaymentProperties.Stripe#worstCallTime})
     * vẫn xong trước khi khóa hết hạn, không có hai lượt chạy chồng nhau.
     */
    Duration WORK_BUDGET = Duration.ofMinutes(4);

    RefundRun retryPending(int limit);
}
