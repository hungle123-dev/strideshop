package com.strideshop.cart.domain.exception;

import com.strideshop.common.domain.error.ResourceConflictException;

/**
 * Dòng giỏ vượt giới hạn mỗi SKU (BD-03). 409 vì đó là xung đột với số đã có trong giỏ (BD-06): số
 * lượng gửi lên ngoài 1–5 đã bị chặn là 400 ở tầng web trước khi tới domain.
 */
public class CartLineLimitExceededException extends ResourceConflictException {

    public CartLineLimitExceededException(int max, int quantity) {
        super(
                "CART_LINE_LIMIT_EXCEEDED",
                "At most " + max + " of one item per order, got " + quantity);
    }
}
