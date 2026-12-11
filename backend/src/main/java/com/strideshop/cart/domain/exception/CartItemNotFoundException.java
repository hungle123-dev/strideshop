package com.strideshop.cart.domain.exception;

import java.util.UUID;

import com.strideshop.common.domain.error.ResourceNotFoundException;

public class CartItemNotFoundException extends ResourceNotFoundException {

    public CartItemNotFoundException(UUID skuId) {
        super("CART_ITEM_NOT_FOUND", "SKU " + skuId + " is not in the cart");
    }
}
