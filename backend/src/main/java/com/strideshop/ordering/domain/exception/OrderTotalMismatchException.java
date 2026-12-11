package com.strideshop.ordering.domain.exception;

import com.strideshop.common.domain.error.ValidationException;

public class OrderTotalMismatchException extends ValidationException {

    public OrderTotalMismatchException(String message) {
        super("ORDER_TOTAL_MISMATCH", message);
    }
}
