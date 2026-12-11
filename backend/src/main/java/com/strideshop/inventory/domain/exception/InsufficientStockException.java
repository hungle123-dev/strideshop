package com.strideshop.inventory.domain.exception;

import java.util.UUID;

import com.strideshop.common.domain.error.ResourceConflictException;

import lombok.Getter;

/** Số lượng yêu cầu vượt quá hàng còn bán được của một SKU. */
@Getter
public class InsufficientStockException extends ResourceConflictException {

    private final UUID skuId;
    private final int requested;
    private final int available;

    public InsufficientStockException(UUID skuId, int requested, int available) {
        super(
                "INSUFFICIENT_STOCK",
                "SKU " + skuId + ": requested " + requested + ", available " + available);
        this.skuId = skuId;
        this.requested = requested;
        this.available = available;
    }
}
