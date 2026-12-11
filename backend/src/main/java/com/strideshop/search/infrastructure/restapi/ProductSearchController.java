package com.strideshop.search.infrastructure.restapi;

import java.util.List;

import org.springframework.data.domain.Page;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.strideshop.common.web.request.UIPageRequestInput;
import com.strideshop.common.web.response.UIPageResponse;
import com.strideshop.search.application.dto.ProductCardView;
import com.strideshop.search.application.dto.ProductSearchCriteria;
import com.strideshop.search.application.dto.ProductSort;
import com.strideshop.search.application.port.driving.ProductSearchQueryUseCase;
import com.strideshop.search.infrastructure.restapi.uidto.response.ProductCardResponse;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;

@Tag(name = "Search")
@RestController
@RequiredArgsConstructor
public class ProductSearchController {

    private final ProductSearchQueryUseCase productSearch;

    /**
     * Tham số nhiều giá trị nhận dạng {@code color=black,white} hoặc lặp lại {@code
     * color=black&color=white}. {@code size} là cỡ giày/áo; cỡ trang là {@code pageSize}. {@code
     * page} đếm từ 1; {@code pageSize} vượt {@value UIPageRequestInput#MAX_SIZE} thì hạ về trần.
     */
    @Operation(summary = "Danh sách sản phẩm (PLP): lọc, sắp xếp, phân trang")
    @GetMapping("/api/v1/products")
    public ResponseEntity<UIPageResponse<ProductCardResponse>> search(
            @RequestParam(required = false) String category,
            @RequestParam(required = false) List<String> gender,
            @RequestParam(required = false) List<String> line,
            @RequestParam(required = false) List<String> color,
            @RequestParam(required = false) List<String> sport,
            @RequestParam(required = false) List<String> size,
            @RequestParam(required = false) Long priceMin,
            @RequestParam(required = false) Long priceMax,
            @RequestParam(defaultValue = "false") boolean onSale,
            @RequestParam(defaultValue = "newest") String sort,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "" + ProductSearchCriteria.DEFAULT_PAGE_SIZE)
                    int pageSize) {
        UIPageRequestInput pr = UIPageRequestInput.of(page, pageSize);
        Page<ProductCardView> found =
                productSearch.search(
                        new ProductSearchCriteria(
                                category,
                                gender,
                                line,
                                color,
                                sport,
                                size,
                                priceMin,
                                priceMax,
                                onSale,
                                ProductSort.fromParam(sort),
                                pr.getPage(),
                                pr.getSize()));
        return ResponseEntity.ok(
                UIPageResponse.from(
                        found.getContent().stream().map(ProductCardResponse::from).toList(),
                        found));
    }
}
