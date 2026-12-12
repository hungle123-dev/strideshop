package com.strideshop.inventory.application.port.driving;

import java.time.Instant;
import java.util.UUID;

/**
 * Job hết hạn chưa đóng được đơn của lượt giữ này (tiền chưa ngã ngũ, hoặc lỗi): đừng đưa nó vào lô
 * tới trước {@code until}, để nó không chiếm chỗ của các lượt quá hạn khác (ORD-07).
 */
public interface DeferOverdueHoldUseCase {

    /**
     * @return {@code true} nếu lượt giữ của đơn còn {@code ACTIVE} (đã hoãn); {@code false} nếu nó
     *     đã được trừ kho hoặc nhả từ trước (hoặc đơn không có lượt giữ)
     */
    boolean defer(UUID orderId, Instant until);
}
