package com.strideshop.search.application.port.driving;

import java.util.List;

import com.strideshop.search.application.dto.ProductSuggestionView;

public interface SuggestProductsUseCase {

    /** Gợi ý khi gõ (FR-SRCH-07); dưới 2 ký tự thì không gợi ý gì. */
    List<ProductSuggestionView> suggest(String q);
}
