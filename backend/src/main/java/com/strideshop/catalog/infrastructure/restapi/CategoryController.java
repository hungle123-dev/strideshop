package com.strideshop.catalog.infrastructure.restapi;

import java.time.Duration;
import java.util.List;

import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.strideshop.catalog.application.port.driving.CategoryQueryUseCase;
import com.strideshop.catalog.infrastructure.restapi.uidto.response.CategoryNodeResponse;
import com.strideshop.common.web.response.UIApiResponse;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;

@Tag(name = "Catalog")
@RestController
@RequestMapping("/api/v1/categories")
@RequiredArgsConstructor
public class CategoryController {

    /** Cây danh mục ít khi đổi; client và CDN được giữ 5 phút. */
    static final CacheControl TREE_CACHE = CacheControl.maxAge(Duration.ofMinutes(5)).cachePublic();

    private final CategoryQueryUseCase categoryQuery;

    @Operation(summary = "Cây danh mục cho menu: Gender › Category › Sub-category")
    @GetMapping("/tree")
    public ResponseEntity<UIApiResponse<List<CategoryNodeResponse>>> tree() {
        return ResponseEntity.ok()
                .cacheControl(TREE_CACHE)
                .body(
                        UIApiResponse.of(
                                categoryQuery.getTree().stream()
                                        .map(CategoryNodeResponse::from)
                                        .toList()));
    }
}
