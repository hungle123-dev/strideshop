package com.strideshop.pricing.domain.model;

import java.util.UUID;

import com.strideshop.common.domain.model.Money;
import com.strideshop.common.domain.util.Preconditions;

/**
 * Một dòng giỏ hàng theo góc nhìn của pricing: giá hiện hành (giá sale nếu có) và các thông tin
 * khuyến mãi cần. Tầng application dựng từ dữ liệu catalog; pricing không đọc model catalog.
 */
public record PricedLine(
        UUID skuId, UUID categoryId, Money unitPrice, int quantity, boolean promotionExcluded) {

    public PricedLine {
        Preconditions.requireNonNull(skuId, "skuId");
        Preconditions.requireNonNull(categoryId, "categoryId");
        Preconditions.requireNonNull(unitPrice, "unitPrice");
        if (quantity < 1) {
            throw new IllegalArgumentException("Quantity must be positive: " + quantity);
        }
    }

    public Money lineTotal() {
        return unitPrice.times(quantity);
    }
}
