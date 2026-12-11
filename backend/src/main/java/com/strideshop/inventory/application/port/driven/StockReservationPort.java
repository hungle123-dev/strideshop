package com.strideshop.inventory.application.port.driven;

import java.util.UUID;

/**
 * Giữ hàng trực tiếp trong DB bằng một câu UPDATE có điều kiện (ADR-0005), không đọc rồi ghi: an
 * toàn khi nhiều checkout cùng tranh một SKU. Gọi bên trong transaction của service; dòng bị khoá
 * tới khi transaction kết thúc.
 */
public interface StockReservationPort {

    /**
     * Tăng {@code reserved} thêm {@code quantity} nếu còn đủ hàng, kèm một dòng {@code
     * inventory_movement}.
     *
     * @return {@code false} nếu không đủ hàng (hoặc SKU không có tồn kho); không đổi gì cả
     */
    boolean tryReserve(UUID skuId, int quantity, UUID orderId);

    /**
     * Trừ {@code quantity} khỏi cả {@code on_hand} và {@code reserved} (hàng giữ thành hàng bán),
     * kèm một dòng {@code inventory_movement} lý do {@code COMMIT}.
     *
     * @return {@code false} nếu SKU không còn giữ đủ {@code quantity}; không đổi gì cả
     */
    boolean commit(UUID skuId, int quantity, UUID orderId);
}
