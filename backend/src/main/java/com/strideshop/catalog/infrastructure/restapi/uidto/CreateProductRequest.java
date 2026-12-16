package com.strideshop.catalog.infrastructure.restapi.uidto;

import java.util.Map;
import java.util.UUID;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import com.strideshop.catalog.application.dto.CreateProductCommand;
import com.strideshop.catalog.domain.model.Gender;
import com.strideshop.catalog.domain.model.ProductDetails;
import com.strideshop.catalog.domain.model.ProductLine;

/** {@code POST /admin/products}: sản phẩm mới ở trạng thái DRAFT. */
public record CreateProductRequest(
        @NotBlank @Size(max = 150) String name,
        @Size(max = 5000) String description,
        @NotNull ProductLine line,
        @NotNull Gender gender,
        @NotNull UUID categoryId,
        @Size(max = 30) Map<@NotBlank @Size(max = 50) String, @NotBlank @Size(max = 200) String> attributes,
        boolean promotionExcluded) {

    public CreateProductCommand toCommand(UUID adminId) {
        return new CreateProductCommand(adminId, details());
    }

    private ProductDetails details() {
        return new ProductDetails(
                name,
                description,
                line,
                gender,
                categoryId,
                attributes == null ? Map.of() : attributes,
                promotionExcluded);
    }
}
