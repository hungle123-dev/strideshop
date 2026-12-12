package com.strideshop.catalog.application.dto;

import java.util.UUID;

import com.strideshop.common.application.dto.MoneyView;

import lombok.Builder;

/**
 * Thông tin một SKU cho module khác (giỏ hàng D-6, checkout ORD-02): giá là giá hiện tại của
 * catalog.
 *
 * @param salePrice {@code null} khi không sale
 * @param imageUrl ảnh đầu của colorway, {@code null} khi chưa có ảnh
 * @param categoryId danh mục của sản phẩm, để pricing áp mã giảm giá theo danh mục
 * @param promotionExcluded sản phẩm không nhận mã giảm giá (BD-04)
 */
@Builder
public record SkuSummaryView(
        UUID skuId,
        String productSlug,
        String productName,
        String colorwayCode,
        String colorName,
        String sizeLabel,
        String imageUrl,
        MoneyView listPrice,
        MoneyView salePrice,
        UUID categoryId,
        boolean promotionExcluded) {

    /**
     * Giá khách trả cho một đơn vị lúc này: giá sale nếu có, không thì giá gốc. Luật nằm một chỗ
     * (như {@code Colorway.effectivePrice}) để giỏ và checkout không bao giờ tính khác nhau.
     */
    public MoneyView effectivePrice() {
        return salePrice != null ? salePrice : listPrice;
    }
}
