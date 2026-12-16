package com.strideshop.identity.application.port.driving;

import java.time.Instant;

/** Xóa phiên đăng nhập đã kết thúc quá 30 ngày cùng refresh token của chúng (CART-06, TD-20). */
public interface PurgeEndedSessionsUseCase {

    /**
     * Xóa theo lô {@code batchSize} phiên tới khi hết hoặc đủ {@code maxBatches} lô; lô lỗi thì
     * dừng, lần chạy sau làm tiếp.
     *
     * @return số phiên đã xóa
     */
    int purge(Instant now, int batchSize, int maxBatches);
}
