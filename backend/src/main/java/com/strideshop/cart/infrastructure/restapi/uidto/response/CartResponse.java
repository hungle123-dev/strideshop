package com.strideshop.cart.infrastructure.restapi.uidto.response;

import java.util.List;
import java.util.UUID;

import com.strideshop.cart.application.dto.CartLineView;
import com.strideshop.cart.application.dto.CartView;
import com.strideshop.cart.domain.model.CartLine;
import com.strideshop.common.application.dto.MoneyView;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * Giỏ trả cho frontend (docs/06 §4.2). Không có id giỏ: id chỉ nằm trong cookie HttpOnly.
 *
 * @param subtotal {@code null} khi giỏ không có dòng nào còn bán
 * @param maxQuantityPerLine số lượng tối đa mỗi SKU (BD-06), để frontend không chép hằng số
 */
public record CartResponse(
        List<CartLineResponse> lines,
        int totalQuantity,
        @Schema(nullable = true) MoneyView subtotal,
        int maxQuantityPerLine) {

    public static CartResponse from(CartView view) {
        return new CartResponse(
                view.lines().stream().map(CartLineResponse::from).toList(),
                view.totalQuantity(),
                view.subtotal(),
                CartLine.MAX_QUANTITY);
    }

    /**
     * {@code available = false}: sản phẩm không còn bán, chỉ còn {@code skuId}, {@code quantity}.
     */
    public record CartLineResponse(
            UUID skuId,
            int quantity,
            boolean available,
            @Schema(nullable = true) String productSlug,
            @Schema(nullable = true) String productName,
            @Schema(nullable = true) String colorwayCode,
            @Schema(nullable = true) String colorName,
            @Schema(nullable = true) String sizeLabel,
            @Schema(nullable = true) String imageUrl,
            @Schema(nullable = true) MoneyView unitPrice,
            @Schema(nullable = true) MoneyView listPrice,
            @Schema(nullable = true) MoneyView lineTotal) {

        static CartLineResponse from(CartLineView view) {
            return new CartLineResponse(
                    view.skuId(),
                    view.quantity(),
                    view.available(),
                    view.productSlug(),
                    view.productName(),
                    view.colorwayCode(),
                    view.colorName(),
                    view.sizeLabel(),
                    view.imageUrl(),
                    view.unitPrice(),
                    view.listPrice(),
                    view.lineTotal());
        }
    }
}
