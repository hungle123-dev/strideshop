package com.strideshop.search.infrastructure.restapi.uidto.response;

import com.strideshop.search.application.dto.ProductSuggestionView;
import com.strideshop.search.infrastructure.restapi.uidto.response.ProductCardResponse.PriceResponse;

import io.swagger.v3.oas.annotations.media.Schema;

/** Một gợi ý khi gõ (FR-SRCH-07). */
public record ProductSuggestionResponse(
        String colorwayCode,
        String productSlug,
        String name,
        String colorName,
        @Schema(nullable = true) String imageUrl,
        PriceResponse price) {

    public static ProductSuggestionResponse from(ProductSuggestionView view) {
        return new ProductSuggestionResponse(
                view.colorwayCode(),
                view.productSlug(),
                view.name(),
                view.colorName(),
                view.imageUrl(),
                PriceResponse.from(view.price()));
    }
}
