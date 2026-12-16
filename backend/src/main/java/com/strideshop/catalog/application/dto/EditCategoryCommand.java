package com.strideshop.catalog.application.dto;

import java.util.UUID;

/**
 * @param version bản admin đã đọc; khác bản đang lưu thì 409
 */
public record EditCategoryCommand(
        UUID adminId, UUID categoryId, long version, String name, int sortOrder, boolean hidden) {}
