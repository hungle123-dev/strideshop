package com.strideshop.inventory.infrastructure.restapi.uidto.response;

import java.util.UUID;

import com.strideshop.inventory.application.dto.StockView;

/**
 * @param onHand số đôi đang nằm trong kho
 * @param reserved trong đó, số đang giữ cho khách chờ thanh toán
 * @param available còn bán được
 */
public record StockResponse(UUID skuId, int onHand, int reserved, int available) {

    public static StockResponse from(StockView view) {
        return new StockResponse(view.skuId(), view.onHand(), view.reserved(), view.available());
    }
}
