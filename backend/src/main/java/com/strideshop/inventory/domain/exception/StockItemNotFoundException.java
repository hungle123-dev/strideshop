package com.strideshop.inventory.domain.exception;

import java.util.UUID;

import com.strideshop.common.domain.error.ResourceNotFoundException;

public class StockItemNotFoundException extends ResourceNotFoundException {

    public StockItemNotFoundException(UUID skuId) {
        super("SKU_NOT_FOUND", "SKU " + skuId + " has no stock record");
    }
}
