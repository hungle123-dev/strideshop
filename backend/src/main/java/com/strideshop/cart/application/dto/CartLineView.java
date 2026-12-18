package com.strideshop.cart.application.dto;

import java.util.UUID;

import com.strideshop.cart.domain.model.CartLine;
import com.strideshop.catalog.application.dto.SkuSummaryView;
import com.strideshop.common.application.dto.MoneyView;
import com.strideshop.inventory.application.dto.StockCheckView;

import lombok.Builder;

/**
 * Một dòng giỏ. {@code available = false}: sản phẩm không còn bán (bị gỡ), chỉ còn {@code skuId} và
 * {@code quantity} để khách xóa dòng (BD-08); các trường khác {@code null}.
 *
 * @param unitPrice giá hiệu lực hiện tại (giá sale nếu có)
 * @param listPrice giá gốc, để hiện giá gạch khi đang sale
 * @param stock kho có đủ cho {@code quantity} không: {@code IN_STOCK}, {@code SHORT} (còn nhưng ít
 *     hơn), {@code OUT} (FR-CART-05); {@code null} khi dòng không còn bán
 * @param maxQuantity số lượng tối đa chọn được cho dòng này: {@code min(5, còn bán)} (REV-07, Q-4).
 *     Trên 5 thì vẫn là 5, nên số tồn thật không lộ; {@code 0} khi hết hàng hoặc không còn bán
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
        String stock,
        int maxQuantity) {

    public static CartLineView unavailable(UUID skuId, int quantity) {
        return CartLineView.builder().skuId(skuId).quantity(quantity).available(false).build();
    }

    public static CartLineView of(SkuSummaryView sku, int quantity, StockCheckView stock) {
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
                .stock(stock.coverage().name())
                .maxQuantity(Math.min(CartLine.MAX_QUANTITY, stock.orderable()))
                .build();
    }
}
