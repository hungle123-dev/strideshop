package com.strideshop.catalog.application.dto;

import java.util.UUID;

import com.strideshop.catalog.domain.model.Category;

/** Một danh mục cho admin, kể cả danh mục đang ẩn. */
public record AdminCategoryView(
        UUID id,
        UUID parentId,
        String slug,
        String name,
        String path,
        int sortOrder,
        boolean hidden,
        long version) {

    public static AdminCategoryView of(Category category) {
        return new AdminCategoryView(
                category.getId(),
                category.getParentId(),
                category.getSlug(),
                category.getName(),
                category.getPath(),
                category.getSortOrder(),
                category.isHidden(),
                category.getVersion());
    }
}
