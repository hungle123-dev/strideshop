package com.strideshop.cart.application.dto;

import java.util.UUID;

import com.strideshop.catalog.application.dto.SkuSummaryView;
import com.strideshop.common.application.dto.MoneyView;

import lombok.Builder;

/**
 * Một dòng giỏ. {@code available = false}: sản phẩm không còn bán (bị gỡ), chỉ còn {@code skuId} và
 * {@code quantity} để khách xóa dòng (BD-08); các trường khác {@code null}.
 *
 * @param unitPrice giá hiệu lực hiện tại (giá sale nếu có)
 * @param listPrice giá gốc, để hiện giá gạch khi đang sale
 * @param stock kho có đủ cho {@code quantity} không: {@code IN_STOCK}, {@code SHORT} (còn nhưng ít
 *     hơn), {@code OUT} (FR-CART-05); {@code null} khi dòng không còn bán
 */
@Builder
public record CartLineView(
        UUID skuId,
        int quantity,
        boolean available,
        String productSlug,
        String productName,
        String colorwayCode,
        String colorName,
        String sizeLabel,
        String imageUrl,
        MoneyView unitPrice,
        MoneyView listPrice,
        MoneyView lineTotal,
        String stock) {

    public static CartLineView unavailable(UUID skuId, int quantity) {
        return CartLineView.builder().skuId(skuId).quantity(quantity).available(false).build();
    }

    public static CartLineView of(SkuSummaryView sku, int quantity, String stock) {
        MoneyView unit = sku.effectivePrice();
        return CartLineView.builder()
                .skuId(sku.skuId())
                .quantity(quantity)
                .available(true)
                .productSlug(sku.productSlug())
                .productName(sku.productName())
                .colorwayCode(sku.colorwayCode())
                .colorName(sku.colorName())
                .sizeLabel(sku.sizeLabel())
                .imageUrl(sku.imageUrl())
                .unitPrice(unit)
                .listPrice(sku.listPrice())
                .lineTotal(
                        new MoneyView(Math.multiplyExact(unit.amount(), quantity), unit.currency()))
                .stock(stock)
                .build();
    }
}
