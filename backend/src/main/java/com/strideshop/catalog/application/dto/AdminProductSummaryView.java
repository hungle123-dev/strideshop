package com.strideshop.catalog.application.dto;

import java.time.Instant;
import java.util.UUID;

import com.strideshop.catalog.domain.model.Gender;
import com.strideshop.catalog.domain.model.ProductLine;
import com.strideshop.catalog.domain.model.ProductStatus;

/**
 * Một dòng trong danh sách sản phẩm của admin.
 *
 * @param imageUrl ảnh đầu của colorway đầu tiên, {@code null} khi chưa có ảnh
 * @param updatedAt lần sửa cuối, tính cả colorway và SKU
 */
public record AdminProductSummaryView(
        UUID id,
        String slug,
        String name,
        ProductLine line,
        Gender gender,
        UUID categoryId,
        ProductStatus status,
        int colorwayCount,
        String imageUrl,
        Instant updatedAt) {}
