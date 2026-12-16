package com.strideshop.cart.application.port.driving;

import java.time.Instant;

/** Xóa giỏ vãng lai không đổi gì quá 30 ngày (CART-06, DISC-01). */
public interface PurgeAbandonedCartsUseCase {

    /**
     * Đi hết các giỏ quá hạn lúc {@code now}, mỗi lô {@code batchSize} giỏ, tối đa {@code
     * maxBatches} lô (phần còn lại để lần chạy sau). Lô nào lỗi thì ghi log và đi tiếp lô sau.
     */
    PurgeRun purge(Instant now, int batchSize, int maxBatches);

    /**
     * @param deleted giỏ đã xóa
     * @param kept giỏ quá hạn nhưng đang có đơn thẻ chờ trả, giữ lại
     * @param failedBatches lô xóa lỗi, xem log; lần chạy sau thử lại
     */
    record PurgeRun(int deleted, int kept, int failedBatches) {}
}
