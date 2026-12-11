package com.strideshop.catalog.domain.exception;

import com.strideshop.common.domain.error.ValidationException;

public class InvalidProductException extends ValidationException {

    public InvalidProductException(String message) {
        super("VALIDATION_FAILED", message);
    }
}
