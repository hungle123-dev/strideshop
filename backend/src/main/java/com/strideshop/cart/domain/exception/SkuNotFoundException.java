package com.strideshop.cart.domain.exception;

import java.util.UUID;

import com.strideshop.common.domain.error.ResourceNotFoundException;

/** SKU không có, hoặc thuộc sản phẩm chưa publish: không thêm vào giỏ được. */
public class SkuNotFoundException extends ResourceNotFoundException {

    public SkuNotFoundException(UUID skuId) {
        super("SKU_NOT_FOUND", "SKU " + skuId + " does not exist or is not for sale");
    }
}
