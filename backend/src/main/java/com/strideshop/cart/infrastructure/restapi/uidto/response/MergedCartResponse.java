package com.strideshop.cart.infrastructure.restapi.uidto.response;

import java.util.List;
import java.util.UUID;

import com.strideshop.cart.application.dto.MergedCartView;

/**
 * Giỏ của tài khoản sau khi gộp.
 *
 * @param cappedSkuIds các dòng bị giảm số lượng vì hai giỏ cộng lại vượt giới hạn mỗi SKU
 */
public record MergedCartResponse(CartResponse cart, List<UUID> cappedSkuIds) {

    public static MergedCartResponse from(MergedCartView view) {
        return new MergedCartResponse(CartResponse.from(view.cart()), view.cappedSkuIds());
    }
}
