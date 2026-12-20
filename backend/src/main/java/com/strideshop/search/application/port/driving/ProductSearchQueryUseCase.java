package com.strideshop.search.application.port.driving;

import java.util.List;

import org.springframework.data.domain.Page;

import com.strideshop.search.application.dto.ProductCardView;
import com.strideshop.search.application.dto.ProductSearchCriteria;

public interface ProductSearchQueryUseCase {

    List<ProductCardView> cards(List<String> codes);

    /** Trang PLP theo bộ lọc; chỉ colorway của sản phẩm {@code PUBLISHED}. */
    Page<ProductCardView> search(ProductSearchCriteria criteria);
}
