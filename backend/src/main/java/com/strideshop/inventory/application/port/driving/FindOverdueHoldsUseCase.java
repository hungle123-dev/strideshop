package com.strideshop.inventory.application.port.driving;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** Lượt giữ hàng đã quá hạn mà vẫn đang giữ: việc của job hết hạn (ORD-07, FR-CHK-04). */
public interface FindOverdueHoldsUseCase {

    /**
     * Id đơn của tối đa {@code limit} lượt giữ {@code ACTIVE} có {@code expiresAt <= now}, hết hạn
     * sớm nhất trước, trừ lượt đang được hoãn tới sau {@code now} ({@link
     * DeferOverdueHoldUseCase}). Chỉ đọc, không khóa: bên gọi còn phải hỏi cổng thanh toán (ngoài
     * transaction) trước khi nhả.
     */
    List<UUID> overdueOrderIds(Instant now, int limit);
}
