package com.strideshop.catalog.domain.exception;

import java.util.UUID;

import com.strideshop.common.domain.error.ResourceNotFoundException;

public class CatalogSkuNotFoundException extends ResourceNotFoundException {

    public CatalogSkuNotFoundException(UUID id) {
        super("SKU_NOT_FOUND", "No SKU has id " + id);
    }
}
