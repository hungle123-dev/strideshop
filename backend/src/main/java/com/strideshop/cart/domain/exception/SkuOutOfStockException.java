package com.strideshop.cart.domain.exception;

import java.util.UUID;

import com.strideshop.common.domain.error.ResourceConflictException;

/**
 * SKU đã hết hàng nên không thêm vào giỏ được (FR-CAT-05). 409 vì yêu cầu hợp lệ nhưng xung đột với
 * tồn kho hiện tại; giỏ không giữ hàng (BD-01) nên còn hàng lúc thêm vẫn có thể hết lúc thanh toán,
 * khi đó checkout trả {@code INSUFFICIENT_STOCK}.
 */
public class SkuOutOfStockException extends ResourceConflictException {

    public SkuOutOfStockException(UUID skuId) {
        super("OUT_OF_STOCK", "SKU " + skuId + " is out of stock");
    }
}
