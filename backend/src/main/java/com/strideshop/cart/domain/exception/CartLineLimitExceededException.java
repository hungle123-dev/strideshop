package com.strideshop.cart.domain.exception;

import com.strideshop.common.domain.error.ValidationException;

public class CartLineLimitExceededException extends ValidationException {

    public CartLineLimitExceededException(int max, int quantity) {
        super(
                "CART_LINE_LIMIT_EXCEEDED",
                "At most " + max + " of one item per order, got " + quantity);
    }
}
