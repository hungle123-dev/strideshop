package com.strideshop.catalog.application.dto;

import java.util.UUID;

/**
 * @param parentId {@code null} để tạo danh mục gốc
 */
public record CreateCategoryCommand(UUID adminId, UUID parentId, String name, int sortOrder) {}
