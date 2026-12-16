package com.strideshop.catalog.infrastructure.restapi.uidto.response;

import java.time.Instant;
import java.util.UUID;

import com.strideshop.catalog.application.dto.AdminProductSummaryView;
import com.strideshop.catalog.domain.model.Gender;
import com.strideshop.catalog.domain.model.ProductLine;
import com.strideshop.catalog.domain.model.ProductStatus;

/** Một dòng trong {@code GET /admin/products}. */
public record AdminProductSummaryResponse(
        UUID id,
        String slug,
        String name,
        ProductLine line,
        Gender gender,
        UUID categoryId,
        ProductStatus status,
        int colorwayCount,
        String imageUrl,
        Instant updatedAt) {

    public static AdminProductSummaryResponse from(AdminProductSummaryView view) {
        return new AdminProductSummaryResponse(
                view.id(),
                view.slug(),
                view.name(),
                view.line(),
                view.gender(),
                view.categoryId(),
                view.status(),
                view.colorwayCount(),
                view.imageUrl(),
                view.updatedAt());
    }
}
