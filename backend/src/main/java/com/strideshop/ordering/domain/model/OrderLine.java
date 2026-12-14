package com.strideshop.ordering.domain.model;

import java.util.UUID;

import com.strideshop.common.domain.model.Money;
import com.strideshop.common.domain.util.Preconditions;

/**
 * Ảnh chụp một món đã mua (FR-ORD-02): tên, màu, cỡ, ảnh và giá được chép lúc mua, nên đổi catalog
 * sau này không làm đổi đơn cũ.
 */
public record OrderLine(
        UUID skuId,
        String productName,
        String colorName,
        String sizeLabel,
        String imageUrl,
        Money unitPrice,
        int quantity) {

    /** Cùng giới hạn với giỏ hàng (FR-CART-01, BD-03). */
    public static final int MAX_QUANTITY = 5;

    public OrderLine {
        Preconditions.requireNonNull(skuId, "skuId");
        productName = Preconditions.requireNotBlank(productName, "productName").strip();
        colorName = Preconditions.requireNotBlank(colorName, "colorName").strip();
        sizeLabel = Preconditions.requireNotBlank(sizeLabel, "sizeLabel").strip();
        imageUrl = Preconditions.requireNotBlank(imageUrl, "imageUrl").strip();
        Preconditions.requireNonNull(unitPrice, "unitPrice");
        if (quantity < 1 || quantity > MAX_QUANTITY) {
            // giỏ đã chặn từ trước (CART_LINE_LIMIT_EXCEEDED): tới được đây là lỗi lập trình
            throw new IllegalArgumentException(
                    "Quantity must be 1.." + MAX_QUANTITY + ": " + quantity);
        }
    }

    public Money lineTotal() {
        return unitPrice.times(quantity);
    }
}
