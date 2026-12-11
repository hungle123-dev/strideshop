package com.strideshop.catalog.domain.exception;

import com.strideshop.common.domain.error.ValidationException;

public class InvalidCategoryException extends ValidationException {

    public InvalidCategoryException(String message) {
        super("VALIDATION_FAILED", message);
    }
}
