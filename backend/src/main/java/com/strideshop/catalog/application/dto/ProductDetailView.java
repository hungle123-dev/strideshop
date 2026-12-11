package com.strideshop.catalog.application.dto;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import com.strideshop.common.application.dto.MoneyView;

/**
 * Trang chi tiết sản phẩm (PDP, FR-CAT-02..04, 07, 08): sản phẩm, colorway đang xem kèm size và mức
 * tồn kho, cùng các colorway khác để đổi màu.
 */
public record ProductDetailView(
        String productSlug,
        String name,
        String description,
        String line,
        String gender,
        UUID categoryId,
        Map<String, String> attributes,
        ColorwayDetail colorway,
        List<ColorwaySummary> otherColorways) {

    public record ColorwayDetail(
            String code,
            String colorName,
            List<String> images,
            PriceView price,
            List<String> badges,
            List<SizeView> sizes) {}

    /** {@code sale} và {@code discountPercent} là {@code null} khi không sale. */
    public record PriceView(MoneyView list, MoneyView sale, Integer discountPercent) {}

    /** {@code availability}: {@code IN_STOCK} hoặc {@code OUT} (LOW từ M3); không lộ số lượng. */
    public record SizeView(UUID skuId, String label, String availability) {}

    /** {@code imageUrl} là ảnh đầu tiên, {@code null} khi chưa có ảnh. */
    public record ColorwaySummary(String code, String colorName, String imageUrl) {}
}
