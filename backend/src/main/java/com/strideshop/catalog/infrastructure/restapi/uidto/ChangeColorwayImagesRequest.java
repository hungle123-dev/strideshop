package com.strideshop.catalog.infrastructure.restapi.uidto;

import java.util.List;
import java.util.UUID;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import com.strideshop.catalog.application.dto.ChangeColorwayImagesCommand;
import com.strideshop.catalog.domain.model.Colorway;

/**
 * {@code PUT /admin/colorways/{id}/images}.
 *
 * @param version {@code version} của sản phẩm ở lần đọc gần nhất
 * @param images cả danh sách ảnh sau khi sửa, ảnh chính đứng đầu; tối đa 10
 */
public record ChangeColorwayImagesRequest(
        @NotNull Long version,
        @NotNull @Size(max = Colorway.MAX_IMAGES) List<@NotBlank String> images) {

    public ChangeColorwayImagesCommand toCommand(UUID adminId, UUID colorwayId) {
        return new ChangeColorwayImagesCommand(adminId, colorwayId, version, images);
    }
}
