package com.strideshop.catalog.domain.exception;

import com.strideshop.common.domain.error.ResourceConflictException;

public class DuplicateColorwayException extends ResourceConflictException {

    public DuplicateColorwayException(String productSlug, String colorwayCode) {
        super(
                "DUPLICATE_COLORWAY",
                "Product " + productSlug + " already has colorway " + colorwayCode);
    }
}
