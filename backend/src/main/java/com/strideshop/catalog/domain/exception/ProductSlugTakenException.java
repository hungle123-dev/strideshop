package com.strideshop.catalog.domain.exception;

import com.strideshop.common.domain.error.ResourceConflictException;

public class ProductSlugTakenException extends ResourceConflictException {

    public ProductSlugTakenException(String slug) {
        super("PRODUCT_SLUG_TAKEN", "A product with slug " + slug + " already exists");
    }
}
