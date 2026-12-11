package com.strideshop.catalog.application.dto;

import java.util.List;
import java.util.UUID;

/** Một nút của cây danh mục trả ra API, con đã sắp theo {@code sortOrder}. */
public record CategoryNodeView(
        UUID id, String slug, String name, String path, List<CategoryNodeView> children) {}
