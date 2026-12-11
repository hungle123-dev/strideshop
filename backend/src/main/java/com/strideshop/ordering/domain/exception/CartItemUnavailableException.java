package com.strideshop.ordering.domain.exception;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import com.strideshop.common.domain.error.ResourceConflictException;

import lombok.Getter;

/**
 * Giỏ còn dòng của sản phẩm đã ngừng bán (BD-08): không tính giá được, khách phải xóa dòng đó trước
 * khi thanh toán. Liệt kê mọi SKU như vậy để báo một lần.
 */
@Getter
public class CartItemUnavailableException extends ResourceConflictException {

    private final List<UUID> skuIds;

    public CartItemUnavailableException(List<UUID> skuIds) {
        super("CART_ITEM_UNAVAILABLE", "No longer for sale: " + skuIds);
        this.skuIds = List.copyOf(skuIds);
    }

    @Override
    public Map<String, Object> details() {
        return Map.of("skuIds", skuIds);
    }
}
