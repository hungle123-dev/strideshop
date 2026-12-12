package com.strideshop.ordering.application.port.driving;

import java.time.Instant;

/** Dọn đơn thẻ quá hạn giữ hàng mà chưa trả (ORD-07; FR-CHK-04, BD-10, ADR-0010). */
public interface ExpireOverdueOrdersUseCase {

    /**
     * Xử lý tối đa {@code limit} đơn có lượt giữ hàng quá hạn lúc {@code now}. Đơn nào lỗi thì ghi
     * log và đi tiếp đơn sau; lần chạy sau thử lại.
     */
    ExpiryRun expireOverdue(Instant now, int limit);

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
