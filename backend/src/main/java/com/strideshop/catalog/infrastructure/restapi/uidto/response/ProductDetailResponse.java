package com.strideshop.catalog.infrastructure.restapi.uidto.response;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import com.strideshop.catalog.application.dto.ProductDetailView;
import com.strideshop.common.application.dto.MoneyView;

import io.swagger.v3.oas.annotations.media.Schema;

/** Trang chi tiết sản phẩm (docs/06 §4.1). */
public record ProductDetailResponse(
        String productSlug,
        String name,
        @Schema(nullable = true) String description,
        String line,
        String gender,
        UUID categoryId,
        Map<String, String> attributes,
        ColorwayResponse colorway,
        List<ColorwaySummaryResponse> otherColorways) {

    public static ProductDetailResponse from(ProductDetailView view) {
        return new ProductDetailResponse(
                view.productSlug(),
                view.name(),
                view.description(),
                view.line(),
                view.gender(),
                view.categoryId(),
                view.attributes(),
                ColorwayResponse.from(view.colorway()),
                view.otherColorways().stream().map(ColorwaySummaryResponse::from).toList());
    }

    public record ColorwayResponse(
            String code,
            String colorName,
            List<String> images,
            PriceResponse price,
            List<String> badges,
            List<SizeResponse> sizes) {

        static ColorwayResponse from(ProductDetailView.ColorwayDetail view) {
            return new ColorwayResponse(
                    view.code(),
                    view.colorName(),
                    view.images(),
                    PriceResponse.from(view.price()),
                    view.badges(),
                    view.sizes().stream().map(SizeResponse::from).toList());
        }
    }

    /** {@code sale} và {@code discountPercent} là {@code null} khi không sale. */
    public record PriceResponse(
            MoneyView list,
            @Schema(nullable = true) MoneyView sale,
            @Schema(nullable = true) Integer discountPercent) {

        static PriceResponse from(ProductDetailView.PriceView view) {
            return new PriceResponse(view.list(), view.sale(), view.discountPercent());
        }
    }

    /** {@code availability}: {@code IN_STOCK}, {@code LOW} hoặc {@code OUT}; không lộ số lượng. */
    public record SizeResponse(UUID skuId, String label, String availability) {

        static SizeResponse from(ProductDetailView.SizeView view) {
            return new SizeResponse(view.skuId(), view.label(), view.availability());
        }
    }

    public record ColorwaySummaryResponse(
            String code, String colorName, @Schema(nullable = true) String imageUrl) {

        static ColorwaySummaryResponse from(ProductDetailView.ColorwaySummary view) {
            return new ColorwaySummaryResponse(view.code(), view.colorName(), view.imageUrl());
        }
    }
}
