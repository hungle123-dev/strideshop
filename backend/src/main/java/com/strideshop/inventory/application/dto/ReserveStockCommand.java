package com.strideshop.inventory.application.dto;

import java.util.List;
import java.util.UUID;

/**
 * Giữ hàng cho mọi dòng của một đơn (FR-CHK-02). Dòng trùng SKU được gộp. Chỉ dùng kiểu thường để
 * module ordering gọi được mà không phụ thuộc {@code inventory.domain}.
 */
public record ReserveStockCommand(UUID orderId, List<Line> lines) {

    public record Line(UUID skuId, int quantity) {}
}
