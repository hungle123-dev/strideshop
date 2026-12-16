package com.strideshop.catalog.domain.exception;

import java.util.UUID;

import com.strideshop.common.domain.error.ResourceNotFoundException;

public class ProductNotFoundException extends ResourceNotFoundException {

    public ProductNotFoundException(UUID id) {
        super("PRODUCT_NOT_FOUND", "No product has id " + id);
    }

    public ProductNotFoundException(String colorwayCode) {
        super("PRODUCT_NOT_FOUND", "No published product has colorway " + colorwayCode);
    }
}
