package com.strideshop.ordering.domain.exception;

import com.strideshop.common.domain.error.ResourceConflictException;

/** Checkout khi giỏ không có dòng nào (chưa có cookie, giỏ đã mất hoặc đã xóa hết). */
public class CartEmptyException extends ResourceConflictException {

    public CartEmptyException() {
        super("CART_EMPTY", "The cart is empty");
    }
}
