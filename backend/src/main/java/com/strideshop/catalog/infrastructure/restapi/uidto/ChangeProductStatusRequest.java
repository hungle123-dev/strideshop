package com.strideshop.catalog.infrastructure.restapi.uidto;

import java.util.UUID;

import jakarta.validation.constraints.NotNull;

import com.strideshop.catalog.application.dto.ChangeProductStatusCommand;

/**
 * Body của {@code publish} và {@code archive}.
 *
 * @param version {@code version} của lần đọc gần nhất
 */
public record ChangeProductStatusRequest(@NotNull Long version) {

    public ChangeProductStatusCommand toCommand(UUID adminId, UUID productId) {
        return new ChangeProductStatusCommand(adminId, productId, version);
    }
}
