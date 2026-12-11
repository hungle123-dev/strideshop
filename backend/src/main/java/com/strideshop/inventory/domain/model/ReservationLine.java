package com.strideshop.inventory.domain.model;

import java.util.UUID;

import com.strideshop.common.domain.util.Preconditions;

public record ReservationLine(UUID skuId, int quantity) {

    public ReservationLine {
        Preconditions.requireNonNull(skuId, "skuId");
        if (quantity < 1) {
            throw new IllegalArgumentException("Quantity must be positive: " + quantity);
        }
    }
}
