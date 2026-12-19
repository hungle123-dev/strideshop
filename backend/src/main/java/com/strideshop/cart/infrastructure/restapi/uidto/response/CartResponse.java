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
        int maxQuantityPerLine,
        @Schema(
                        nullable = true,
                        description =
                                "Hàng của một đơn chưa trả vừa về lại giỏ (hết hạn, hủy, đổi cách"
                                        + " trả). Còn tới khi khách sửa giỏ hoặc đặt đơn")
                RestoredResponse restored) {

    public static CartResponse from(CartView view) {
        return new CartResponse(
                view.lines().stream().map(CartLineResponse::from).toList(),
                view.totalQuantity(),
                view.subtotal(),
                CartLine.MAX_QUANTITY,
                view.restored() == null
                        ? null
                        : new RestoredResponse(
                                view.restored().orderNumber(), view.restored().capped()));
    }

    /**
     * @param capped có dòng bị cắt ở {@code maxQuantityPerLine}: giỏ ít hơn đơn
     */
    public record RestoredResponse(String orderNumber, boolean capped) {}

    /**
     * {@code available = false}: sản phẩm không còn bán, chỉ còn {@code skuId}, {@code quantity}.
     *
     * @param stock kho có đủ cho {@code quantity} không (FR-CART-05): {@code SHORT} là còn nhưng ít
     *     hơn, {@code OUT} là hết; chỉ là mức, không có con số tồn (docs/08 §4)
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
            @Schema(nullable = true) MoneyView lineTotal,
            @Schema(
                            nullable = true,
                            allowableValues = {"IN_STOCK", "SHORT", "OUT"})
                    String stock,
            @Schema(
                            description =
                                    "Số lượng tối đa chọn được: min(5, còn bán); 0 khi hết hoặc"
                                            + " không còn bán. Không bao giờ là số tồn thật")
                    int maxQuantity) {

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
                    view.lineTotal(),
                    view.stock(),
                    view.maxQuantity());
        }
    }
}
