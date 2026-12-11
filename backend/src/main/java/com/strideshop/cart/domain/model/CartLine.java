package com.strideshop.cart.domain.model;

import java.util.UUID;

import com.strideshop.cart.domain.exception.CartLineLimitExceededException;
import com.strideshop.common.domain.util.Preconditions;

/**
 * Một SKU trong giỏ. Cố ý không lưu giá: giá được tính lại mỗi lần đọc giỏ nên giỏ không bao giờ
 * hiện giá cũ (docs/03 §2.3).
 */
public record CartLine(UUID skuId, int quantity) {

    /** Giới hạn mỗi SKU để chống gom hàng (FR-CART-01, BD-03). */
    public static final int MAX_QUANTITY = 5;

    public CartLine {
        Preconditions.requireNonNull(skuId, "skuId");
        if (quantity < 1) {
            throw new IllegalArgumentException("Quantity must be positive: " + quantity);
        }
        if (quantity > MAX_QUANTITY) {
            throw new CartLineLimitExceededException(MAX_QUANTITY, quantity);
        }
    }
}
