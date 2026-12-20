package com.strideshop.search.application.service;

import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.strideshop.search.application.dto.ProductSearchCriteria;
import com.strideshop.search.application.dto.ProductSuggestionView;
import com.strideshop.search.application.port.driven.ProductSuggestionReadPort;
import com.strideshop.search.application.port.driving.SuggestProductsUseCase;
import com.strideshop.search.domain.exception.InvalidSearchCriteriaException;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class SuggestProductsService implements SuggestProductsUseCase {

    /** FR-SRCH-07: gợi ý từ 2 ký tự, tối đa 8 sản phẩm. */
    static final int MIN_LENGTH = 2;

    static final int MAX_SUGGESTIONS = 8;

    private final ProductSuggestionReadPort suggestions;

    @Override
    @Transactional(readOnly = true)
    public List<ProductSuggestionView> suggest(String q) {
        String typed = q == null ? "" : q.strip();
        if (typed.length() > ProductSearchCriteria.MAX_QUERY_LENGTH) {
            throw new InvalidSearchCriteriaException(
                    "q must be at most " + ProductSearchCriteria.MAX_QUERY_LENGTH + " characters");
        }
        // Một ký tự khớp gần cả cửa hàng: gợi ý vô nghĩa mà tốn nhất. Ô tìm kiếm cũng không gọi.
        if (typed.length() < MIN_LENGTH) {
            return List.of();
        }
        return suggestions.suggest(typed, MAX_SUGGESTIONS);
    }
}
