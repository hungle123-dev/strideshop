package com.strideshop.inventory.domain.model;

/**
 * Kho có đủ cho số lượng khách đang muốn không (FR-CART-05). Như {@link StockLevel}, chỉ là mức:
 * con số chính xác không lộ ra ngoài (docs/08 §4).
 */
public enum StockCoverage {
    /** Đủ cho cả số lượng đã hỏi. */
    IN_STOCK,
    /** Còn hàng nhưng ít hơn số lượng đã hỏi: giảm số lượng thì có thể mua được. */
    SHORT,
    /** Không còn đơn vị nào để bán. */
    OUT
}
