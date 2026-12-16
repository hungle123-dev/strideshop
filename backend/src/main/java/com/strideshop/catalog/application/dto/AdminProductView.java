package com.strideshop.catalog.application.dto;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import com.strideshop.catalog.domain.model.Badge;
import com.strideshop.catalog.domain.model.Colorway;
import com.strideshop.catalog.domain.model.Gender;
import com.strideshop.catalog.domain.model.Product;
import com.strideshop.catalog.domain.model.ProductLine;
import com.strideshop.catalog.domain.model.ProductStatus;
import com.strideshop.catalog.domain.model.Sku;
import com.strideshop.common.application.dto.MoneyView;

/**
 * Cả sản phẩm cho admin, gồm colorway và SKU đang ẩn. Mọi thao tác sửa trả lại view này, nên client
 * luôn có {@code version} mới cho lần sửa sau.
 */
public record AdminProductView(
        UUID id,
        long version,
        String slug,
        String name,
        String description,
        ProductLine line,
        Gender gender,
        UUID categoryId,
        Map<String, String> attributes,
        boolean promotionExcluded,
        ProductStatus status,
        Instant releasedAt,
        List<ColorwayView> colorways) {

    /**
     * @param badges badge gán tay; NEW tự tính nên không có ở đây
     */
    public record ColorwayView(
            UUID id,
            String code,
            String colorName,
            List<String> colorFamilies,
            MoneyView listPrice,
            MoneyView salePrice,
            List<Badge> badges,
            List<String> images,
            boolean hidden,
            List<SkuView> skus) {}

    public record SkuView(UUID id, String code, String sizeLabel, int sizeOrder, boolean hidden) {}

    public static AdminProductView of(Product product) {
        return new AdminProductView(
                product.getId(),
                product.getVersion(),
                product.getSlug(),
                product.getName(),
                product.getDescription(),
                product.getLine(),
                product.getGender(),
                product.getCategoryId(),
                product.getAttributes(),
                product.isPromotionExcluded(),
                product.getStatus(),
                product.getReleasedAt(),
                product.getColorways().stream().map(AdminProductView::toView).toList());
    }

    private static ColorwayView toView(Colorway colorway) {
        return new ColorwayView(
                colorway.getId(),
                colorway.getCode(),
                colorway.getColorName(),
                colorway.getColorFamilies().stream().sorted().toList(),
                MoneyView.from(colorway.getListPrice()),
                MoneyView.from(colorway.getSalePrice()),
                colorway.getBadges().stream().sorted().toList(),
                colorway.getImages(),
                colorway.isHidden(),
                colorway.getSkus().stream().map(AdminProductView::toView).toList());
    }

    private static SkuView toView(Sku sku) {
        return new SkuView(
                sku.getId(),
                sku.getCode(),
                sku.getSize().label(),
                sku.getSize().sortOrder(),
                sku.isHidden());
    }
}
