package com.strideshop.catalog.infrastructure.restapi.uidto.response;

import java.util.UUID;

import com.strideshop.catalog.application.dto.AdminCategoryView;

/** Một danh mục trong {@code /admin/categories}. */
public record AdminCategoryResponse(
        UUID id,
        UUID parentId,
        String slug,
        String name,
        String path,
        int sortOrder,
        boolean hidden,
        long version) {

    public static AdminCategoryResponse from(AdminCategoryView view) {
        return new AdminCategoryResponse(
                view.id(),
                view.parentId(),
                view.slug(),
                view.name(),
                view.path(),
                view.sortOrder(),
                view.hidden(),
                view.version());
    }
}
