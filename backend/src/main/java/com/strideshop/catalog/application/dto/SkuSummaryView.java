package com.strideshop.catalog.application.dto;

import java.util.UUID;

import com.strideshop.common.application.dto.MoneyView;

import lombok.Builder;

/**
 * Thông tin một SKU để module khác hiển thị (giỏ hàng, D-6): giá là giá hiện tại của catalog.
 *
 * @param salePrice {@code null} khi không sale
 * @param imageUrl ảnh đầu của colorway, {@code null} khi chưa có ảnh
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
        MoneyView salePrice) {}
