package com.strideshop.ordering.domain.exception;

import com.strideshop.common.domain.error.ValidationException;

public class OrderLineLimitExceededException extends ValidationException {

    public OrderLineLimitExceededException(int max, int quantity) {
        super("CART_LINE_LIMIT_EXCEEDED", "Quantity must be 1.." + max + ", got " + quantity);
    }
}
