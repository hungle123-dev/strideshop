package com.strideshop.search.infrastructure.restapi.uidto.response;

import java.math.BigDecimal;
import java.util.List;

import com.strideshop.common.application.dto.MoneyView;
import com.strideshop.search.application.dto.ProductCardView;

import io.swagger.v3.oas.annotations.media.Schema;

/** Một thẻ trên PLP (docs/06 §2). */
public record ProductCardResponse(
        String colorwayCode,
        String productSlug,
        String name,
        String line,
        String gender,
        @Schema(nullable = true) String imageUrl,
        @Schema(nullable = true) String hoverImageUrl,
        PriceResponse price,
        int colorCount,
        List<String> badges,
        RatingResponse rating,
        boolean soldOut) {

    public static ProductCardResponse from(ProductCardView view) {
        return new ProductCardResponse(
                view.colorwayCode(),
                view.productSlug(),
                view.name(),
                view.line(),
                view.gender(),
                view.imageUrl(),
                view.hoverImageUrl(),
                PriceResponse.from(view.price()),
                view.colorCount(),
                view.badges(),
                RatingResponse.from(view.rating()),
                view.soldOut());
    }

    /** {@code sale} và {@code discountPercent} là {@code null} khi không sale. */
    public record PriceResponse(
            MoneyView list,
            @Schema(nullable = true) MoneyView sale,
            @Schema(nullable = true) Integer discountPercent) {

        static PriceResponse from(ProductCardView.PriceView view) {
            return new PriceResponse(view.list(), view.sale(), view.discountPercent());
        }
    }

    public record RatingResponse(BigDecimal average, int count) {

        static RatingResponse from(ProductCardView.RatingView view) {
            return new RatingResponse(view.average(), view.count());
        }
    }
}
