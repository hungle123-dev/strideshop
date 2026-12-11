package com.strideshop.pricing.domain.model;

import java.time.Instant;
import java.util.Set;
import java.util.UUID;

import com.strideshop.common.domain.model.Money;
import com.strideshop.common.domain.util.Preconditions;

/**
 * Điều kiện của mã giảm giá (FR-PROMO-01): khoảng hiệu lực {@code [validFrom, validUntil)}, số lần
 * dùng tối đa, giá trị đơn tối thiểu và danh mục áp dụng (rỗng = mọi danh mục).
 */
public record PromoRules(
        Instant validFrom,
        Instant validUntil,
        int maxUses,
        Money minOrderAmount,
        Set<UUID> categoryIds) {

    public PromoRules {
        Preconditions.requireNonNull(validFrom, "validFrom");
        Preconditions.requireNonNull(validUntil, "validUntil");
        Preconditions.requireNonNull(minOrderAmount, "minOrderAmount");
        if (!validFrom.isBefore(validUntil)) {
            throw new IllegalArgumentException("validFrom must be before validUntil");
        }
        if (maxUses < 1) {
            throw new IllegalArgumentException("maxUses must be positive: " + maxUses);
        }
        categoryIds = categoryIds == null ? Set.of() : Set.copyOf(categoryIds);
    }
}
