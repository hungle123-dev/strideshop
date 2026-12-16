package com.strideshop.catalog.infrastructure.restapi.uidto;

import java.util.UUID;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import com.strideshop.catalog.application.dto.AddSkuCommand;
import com.strideshop.catalog.domain.model.Size;

/**
 * {@code POST /admin/colorways/{id}/skus}.
 *
 * @param version {@code version} của sản phẩm ở lần đọc gần nhất
 * @param sizeLabel nhãn size khách thấy, ví dụ {@code 40 2/3}; không đổi được về sau
 * @param sizeOrder số để xếp size từ nhỏ tới lớn, ví dụ 407 cho {@code 40 2/3}
 */
public record AddSkuRequest(
        @NotNull Long version,
        @NotBlank @jakarta.validation.constraints.Size(max = 20) String sizeLabel,
        @NotNull Integer sizeOrder) {

    public AddSkuCommand toCommand(UUID adminId, UUID colorwayId) {
        return new AddSkuCommand(adminId, colorwayId, version, new Size(sizeLabel, sizeOrder));
    }
}
