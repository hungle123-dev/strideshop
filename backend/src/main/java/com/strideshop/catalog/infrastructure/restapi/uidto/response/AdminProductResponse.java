package com.strideshop.catalog.infrastructure.restapi.uidto.response;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import com.strideshop.catalog.application.dto.AdminProductView;
import com.strideshop.catalog.domain.model.Badge;
import com.strideshop.catalog.domain.model.Gender;
import com.strideshop.catalog.domain.model.ProductLine;
import com.strideshop.catalog.domain.model.ProductStatus;
import com.strideshop.common.application.dto.MoneyView;

/** Cả sản phẩm cho admin; gửi lại {@code version} này ở lần sửa sau. */
public record AdminProductResponse(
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
        List<AdminColorway> colorways) {

    public record AdminColorway(
            UUID id,
            String code,
            String colorName,
            List<String> colorFamilies,
            MoneyView listPrice,
            MoneyView salePrice,
            List<Badge> badges,
            List<String> images,
            boolean hidden,
            List<AdminSku> skus) {

        static AdminColorway from(AdminProductView.ColorwayView view) {
            return new AdminColorway(
                    view.id(),
                    view.code(),
                    view.colorName(),
                    view.colorFamilies(),
                    view.listPrice(),
                    view.salePrice(),
                    view.badges(),
                    view.images(),
                    view.hidden(),
                    view.skus().stream().map(AdminSku::from).toList());
        }
    }

    public record AdminSku(UUID id, String code, String sizeLabel, int sizeOrder, boolean hidden) {

        static AdminSku from(AdminProductView.SkuView view) {
            return new AdminSku(
                    view.id(), view.code(), view.sizeLabel(), view.sizeOrder(), view.hidden());
        }
    }

    public static AdminProductResponse from(AdminProductView view) {
        return new AdminProductResponse(
                view.id(),
                view.version(),
                view.slug(),
                view.name(),
                view.description(),
                view.line(),
                view.gender(),
                view.categoryId(),
                view.attributes(),
                view.promotionExcluded(),
                view.status(),
                view.releasedAt(),
                view.colorways().stream().map(AdminColorway::from).toList());
    }
}
