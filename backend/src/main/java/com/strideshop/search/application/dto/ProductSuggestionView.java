package com.strideshop.search.application.dto;

/**
 * Một gợi ý khi gõ (FR-SRCH-07): một sản phẩm, kèm phối màu khớp chữ nhất để bấm vào là tới đúng
 * trang sản phẩm. {@code imageUrl} là ảnh đầu của phối màu đó, không có thì {@code null}.
 */
public record ProductSuggestionView(
        String colorwayCode,
        String productSlug,
        String name,
        String colorName,
        String imageUrl,
        ProductCardView.PriceView price) {}
