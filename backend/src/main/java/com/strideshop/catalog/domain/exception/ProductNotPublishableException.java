package com.strideshop.catalog.domain.exception;

import com.strideshop.common.domain.error.ResourceConflictException;

public class ProductNotPublishableException extends ResourceConflictException {

    public ProductNotPublishableException(String productSlug) {
        super(
                "PRODUCT_NOT_PUBLISHABLE",
                "Product " + productSlug + " needs at least one colorway with an image and a size");
    }
}
