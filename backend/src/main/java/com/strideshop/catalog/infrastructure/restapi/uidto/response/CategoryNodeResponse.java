package com.strideshop.catalog.infrastructure.restapi.uidto.response;

import java.util.List;
import java.util.UUID;

import com.strideshop.catalog.application.dto.CategoryNodeView;

/** Một nút của cây danh mục; con đã sắp theo {@code sortOrder}. */
public record CategoryNodeResponse(
        UUID id, String slug, String name, String path, List<CategoryNodeResponse> children) {

    public static CategoryNodeResponse from(CategoryNodeView view) {
        return new CategoryNodeResponse(
                view.id(),
                view.slug(),
                view.name(),
                view.path(),
                view.children().stream().map(CategoryNodeResponse::from).toList());
    }
}
