package com.strideshop.search.infrastructure.restapi;

import java.util.List;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.strideshop.common.web.response.UIApiResponse;
import com.strideshop.search.application.port.driving.SuggestProductsUseCase;
import com.strideshop.search.infrastructure.restapi.uidto.response.ProductSuggestionResponse;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;

@Tag(name = "Search")
@RestController
@RequiredArgsConstructor
public class SearchSuggestionController {

    private final SuggestProductsUseCase suggestProducts;

    /**
     * Tối đa 8 sản phẩm có mọi từ khách gõ ở đầu một từ của nó, không phân biệt dấu. Dưới 2 ký tự
     * thì danh sách rỗng; quá 100 ký tự thì 400.
     */
    @Operation(summary = "Gợi ý sản phẩm khi gõ ở ô tìm kiếm")
    @GetMapping("/api/v1/search/suggestions")
    public ResponseEntity<UIApiResponse<List<ProductSuggestionResponse>>> suggestions(
            @RequestParam(defaultValue = "") String q) {
        return ResponseEntity.ok(
                UIApiResponse.of(
                        suggestProducts.suggest(q).stream()
                                .map(ProductSuggestionResponse::from)
                                .toList()));
    }
}
