package com.strideshop.catalog.infrastructure.restapi.uidto;

import java.util.UUID;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import com.strideshop.catalog.application.dto.CreateCategoryCommand;

/**
 * {@code POST /admin/categories}.
 *
 * @param parentId bỏ trống để tạo danh mục gốc
 */
public record CreateCategoryRequest(
        UUID parentId, @NotBlank @Size(max = 100) String name, int sortOrder) {

    public CreateCategoryCommand toCommand(UUID adminId) {
        return new CreateCategoryCommand(adminId, parentId, name, sortOrder);
    }
}
