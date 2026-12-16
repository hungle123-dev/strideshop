package com.strideshop.catalog.infrastructure.restapi.uidto;

import java.util.Set;
import java.util.UUID;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import com.strideshop.catalog.application.dto.EditColorwayCommand;
import com.strideshop.catalog.domain.model.Badge;
import com.strideshop.catalog.domain.model.ColorwayDetails;

/**
 * {@code PUT /admin/colorways/{id}}: thay toàn bộ; bỏ trống {@code salePrice} là hết sale.
 *
 * @param version {@code version} của sản phẩm ở lần đọc gần nhất
 */
public record EditColorwayRequest(
        @NotNull Long version,
        @NotBlank @Size(max = 100) String colorName,
        @NotEmpty @Size(max = 5) Set<@NotNull @Pattern(regexp = "[a-z]{2,20}") String> colorFamilies,
        @NotNull @Valid MoneyRequest listPrice,
        @Valid MoneyRequest salePrice,
        Set<@NotNull Badge> badges,
        @NotNull Boolean hidden) {

    public EditColorwayCommand toCommand(UUID adminId, UUID colorwayId) {
        return new EditColorwayCommand(adminId, colorwayId, version, details(), hidden);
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
