package com.strideshop.pricing.domain.model;

import com.strideshop.common.domain.model.Money;
import com.strideshop.common.domain.util.Preconditions;

/**
 * Điều kiện giao hàng (FR-CHK-10): miễn phí từ {@code freeThreshold}, dưới mức đó tính {@code
 * flatFee}.
 */
public record ShippingPolicy(Money freeThreshold, Money flatFee) {

    public ShippingPolicy {
        Preconditions.requireNonNull(freeThreshold, "freeThreshold");
        Preconditions.requireNonNull(flatFee, "flatFee");
        if (!freeThreshold.currency().equals(flatFee.currency())) {
            throw new IllegalArgumentException("Threshold and fee must use the same currency");
        }
    }
}
