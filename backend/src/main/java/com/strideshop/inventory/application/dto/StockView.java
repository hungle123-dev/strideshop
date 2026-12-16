package com.strideshop.inventory.application.dto;

import java.util.UUID;

import com.strideshop.inventory.domain.model.StockItem;

/**
 * Số thật trong kho, chỉ dành cho admin; khách chỉ thấy mức tồn.
 *
 * @param available hàng còn bán được, {@code onHand - reserved}
 */
public record StockView(UUID skuId, int onHand, int reserved, int available) {

    public static StockView of(StockItem item) {
        return new StockView(
                item.getSkuId(), item.getOnHand(), item.getReserved(), item.available());
    }
}
