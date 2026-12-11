package com.strideshop.catalog.infrastructure.restapi;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.strideshop.catalog.application.dto.ProductDetailView;
import com.strideshop.catalog.application.port.driving.ProductQueryUseCase;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;

@Tag(name = "Catalog")
@RestController
@RequestMapping("/api/v1/products")
@RequiredArgsConstructor
public class ProductController {

    private final ProductQueryUseCase productQuery;

    /** Không cache: mức tồn kho từng size đổi liên tục. */
    @Operation(summary = "Trang chi tiết sản phẩm theo mã colorway")
    @GetMapping("/{colorwayCode}")
    public ProductDetailView detail(@PathVariable String colorwayCode) {
        return productQuery.getByColorwayCode(colorwayCode);
    }
}
