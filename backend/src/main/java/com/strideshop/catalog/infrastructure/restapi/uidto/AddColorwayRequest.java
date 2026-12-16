package com.strideshop.catalog.infrastructure.restapi.uidto;

import java.util.Set;
import java.util.UUID;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import com.strideshop.catalog.application.dto.AddColorwayCommand;
import com.strideshop.catalog.domain.model.Badge;
import com.strideshop.catalog.domain.model.ColorwayDetails;

/**
 * {@code POST /admin/products/{id}/colorways}.
 *
 * @param version {@code version} của sản phẩm ở lần đọc gần nhất
 * @param code mã bài viết, 4–12 ký tự in hoa hoặc số; không đổi được về sau
 * @param colorFamilies nhóm màu dùng để lọc, ví dụ {@code black}
 * @param salePrice bỏ trống khi không sale
 * @param badges badge gán tay; NEW bị từ chối vì tự tính từ ngày phát hành
 */
public record AddColorwayRequest(
        @NotNull Long version,
        @NotNull @Pattern(regexp = "[A-Z0-9]{4,12}") String code,
        @NotBlank @Size(max = 100) String colorName,
        @NotEmpty @Size(max = 5) Set<@NotNull @Pattern(regexp = "[a-z]{2,20}") String> colorFamilies,
        @NotNull @Valid MoneyRequest listPrice,
        @Valid MoneyRequest salePrice,
        Set<@NotNull Badge> badges) {

    public AddColorwayCommand toCommand(UUID adminId, UUID productId) {
        return new AddColorwayCommand(adminId, productId, version, code, details());
    }

    private ColorwayDetails details() {
        return new ColorwayDetails(
                colorName,
                colorFamilies,
                listPrice.toDomain(),
                salePrice == null ? null : salePrice.toDomain(),
                badges == null ? Set.of() : badges);
    }
}
