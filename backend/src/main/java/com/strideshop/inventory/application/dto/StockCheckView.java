package com.strideshop.inventory.application.dto;

/**
 * Kho có đủ cho số lượng khách đang muốn không (FR-CART-05), cho module cart.
 *
 * @param coverage đủ, thiếu hay hết cho số lượng đã hỏi
 * @param orderable số đơn vị còn bán được lúc này (có thể lớn). Chỉ để module gọi cắt ở giới hạn
 *     của nó (giỏ: 5 mỗi size) rồi mới trả ra API; không bao giờ trả thẳng con số này cho khách
 */
public record StockCheckView(Coverage coverage, int orderable) {

    public enum Coverage {
        /** Đủ cho cả số lượng đã hỏi. */
        IN_STOCK,
        /** Còn hàng nhưng ít hơn số lượng đã hỏi. */
        SHORT,
        /** Không còn đơn vị nào để bán. */
        OUT
    }
}
