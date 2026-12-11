package com.strideshop.catalog.domain.exception;

import com.strideshop.common.domain.error.ResourceNotFoundException;

public class ProductNotFoundException extends ResourceNotFoundException {

    public ProductNotFoundException(String colorwayCode) {
        super("PRODUCT_NOT_FOUND", "No published product has colorway " + colorwayCode);
    }
}
