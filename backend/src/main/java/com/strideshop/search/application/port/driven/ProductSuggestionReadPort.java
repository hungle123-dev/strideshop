package com.strideshop.search.application.port.driven;

import java.util.List;

import com.strideshop.search.application.dto.ProductSuggestionView;

public interface ProductSuggestionReadPort {

    /**
     * Sản phẩm đang bán có mọi từ khách gõ ở đầu một từ của nó ("giay ch" khớp "Giày chạy bộ"), mỗi
     * sản phẩm một dòng, bán chạy trước.
     */
    List<ProductSuggestionView> suggest(String q, int limit);
}
