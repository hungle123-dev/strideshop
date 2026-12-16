package com.strideshop.catalog.infrastructure.restapi.uidto;

import java.util.UUID;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import com.strideshop.catalog.application.dto.EditCategoryCommand;

/**
 * {@code PUT /admin/categories/{id}}.
 *
 * @param version {@code version} của lần đọc gần nhất
 */
public record EditCategoryRequest(
        @NotNull Long version,
        @NotBlank @Size(max = 100) String name,
        @NotNull Integer sortOrder,
        @NotNull Boolean hidden) {

    public EditCategoryCommand toCommand(UUID adminId, UUID categoryId) {
        return new EditCategoryCommand(adminId, categoryId, version, name, sortOrder, hidden);
    }
}
