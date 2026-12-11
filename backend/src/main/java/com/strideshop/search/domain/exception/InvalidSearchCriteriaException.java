package com.strideshop.search.domain.exception;

import com.strideshop.common.domain.error.ValidationException;

public class InvalidSearchCriteriaException extends ValidationException {

    public InvalidSearchCriteriaException(String message) {
        super("VALIDATION_FAILED", message);
    }
}
