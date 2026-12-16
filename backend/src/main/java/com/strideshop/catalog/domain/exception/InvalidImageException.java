package com.strideshop.catalog.domain.exception;

import com.strideshop.common.domain.error.ValidationException;

public class InvalidImageException extends ValidationException {

    public InvalidImageException(String message) {
        super("INVALID_IMAGE", message);
    }
}
