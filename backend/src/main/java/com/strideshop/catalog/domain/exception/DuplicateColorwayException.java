package com.strideshop.catalog.domain.exception;

import com.strideshop.common.domain.error.ResourceConflictException;

public class DuplicateColorwayException extends ResourceConflictException {

    /** Mã đã thuộc về một sản phẩm khác. */
    public DuplicateColorwayException() {
        super("DUPLICATE_COLORWAY", "Another product already has this article code");
    }

    public DuplicateColorwayException(String productSlug, String colorwayCode) {
        super(
                "DUPLICATE_COLORWAY",
                "Product " + productSlug + " already has colorway " + colorwayCode);
    }
}
