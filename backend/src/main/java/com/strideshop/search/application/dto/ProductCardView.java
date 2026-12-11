package com.strideshop.search.application.dto;

import java.math.BigDecimal;
import java.util.List;

import com.strideshop.common.application.dto.MoneyView;

/** Một thẻ trên PLP: một colorway của một sản phẩm đã publish (docs/06 §2). */
public record ProductCardView(
        String colorwayCode,
        String productSlug,
        String name,
        String line,
        String gender,
        String imageUrl,
        PriceView price,
        int colorCount,
        List<String> badges,
        RatingView rating,
        boolean soldOut) {

    public record PriceView(MoneyView list, MoneyView sale, Integer discountPercent) {}

    public record RatingView(BigDecimal average, int count) {}
}
