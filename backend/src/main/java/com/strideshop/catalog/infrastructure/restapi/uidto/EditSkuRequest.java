package com.strideshop.catalog.infrastructure.restapi.uidto;

import java.util.UUID;

import jakarta.validation.constraints.NotNull;

import com.strideshop.catalog.application.dto.EditSkuCommand;

/**
 * {@code PUT /admin/skus/{id}}.
 *
 * @param version {@code version} của sản phẩm ở lần đọc gần nhất
 */
public record EditSkuRequest(@NotNull Long version, @NotNull Boolean hidden) {

    public EditSkuCommand toCommand(UUID adminId, UUID skuId) {
        return new EditSkuCommand(adminId, skuId, version, hidden);
    }
}
