package com.strideshop.catalog.infrastructure.restapi.uidto.response;

import java.util.UUID;

import com.strideshop.inventory.application.dto.StockView;

/**
 * Tồn kho một SKU của sản phẩm.
 *
 * @param onHand số đôi đang nằm trong kho
 * @param reserved trong đó, số đang giữ cho khách chờ thanh toán
 * @param available còn bán được
 */
public record SkuStockResponse(UUID skuId, int onHand, int reserved, int available) {

    public static SkuStockResponse from(StockView view) {
        return new SkuStockResponse(view.skuId(), view.onHand(), view.reserved(), view.available());
    }
}
