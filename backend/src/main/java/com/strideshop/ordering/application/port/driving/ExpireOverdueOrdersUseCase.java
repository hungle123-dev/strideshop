package com.strideshop.ordering.application.port.driving;

import java.time.Duration;
import java.time.Instant;

/** Dọn đơn thẻ quá hạn giữ hàng mà chưa trả (ORD-07; FR-CHK-04, BD-10, ADR-0010). */
public interface ExpireOverdueOrdersUseCase {

    /**
     * Xử lý tối đa {@code limit} đơn có lượt giữ hàng quá hạn lúc {@code now}. Đơn nào lỗi thì ghi
     * log và đi tiếp đơn sau; lần chạy sau thử lại.
     */
    ExpiryRun expireOverdue(Instant now, int limit);

    /**
     * Một lượt dừng sau chừng này, đơn còn lại để lượt sau (PAY-01, TD-15). Job giữ khóa tối đa 5
     * phút; mỗi đơn có thể gọi cổng một lần, chậm nhất khoảng 22,5 s ({@code
     * PaymentProperties.Stripe#worstCallTime}): 4 phút cộng một lời gọi vẫn xong trước khi khóa hết
     * hạn.
     */
    Duration WORK_BUDGET = Duration.ofMinutes(4);

    /**
     * Kết quả một lần chạy.
     *
     * @param expired đã nhả hàng, đơn {@code EXPIRED}
     * @param paid hóa ra đã trả, vừa ghi nhận {@code PAID}
     * @param postponed cổng đang xử lý hoặc lỗi, để lần sau
     * @param failed lỗi khác, xem log
     */
    record ExpiryRun(int expired, int paid, int postponed, int failed) {}
}
