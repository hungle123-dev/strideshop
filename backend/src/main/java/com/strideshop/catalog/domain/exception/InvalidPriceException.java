package com.strideshop.catalog.domain.exception;

import com.strideshop.common.domain.error.ValidationException;

public class InvalidPriceException extends ValidationException {

    public InvalidPriceException(String message) {
        super("INVALID_PRICE", message);
    }
}
