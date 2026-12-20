package com.strideshop.search.application.service;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.strideshop.search.application.dto.ProductCardView;
import com.strideshop.search.application.dto.ProductSearchCriteria;
import com.strideshop.search.application.dto.SearchTerms;
import com.strideshop.search.application.port.driven.ProductListingReadPort;
import com.strideshop.search.application.port.driven.SearchTermsReadPort;
import com.strideshop.search.application.port.driving.ProductSearchQueryUseCase;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class ProductSearchQueryService implements ProductSearchQueryUseCase {

    /**
     * Badge NEW kéo dài bao lâu (FR-CAT-07). Bản sao của {@code Product.NEW_BADGE_PERIOD} vì search
     * không được import {@code catalog.domain}; test giữ hai giá trị bằng nhau.
     */
    static final Duration NEW_BADGE_PERIOD = Duration.ofDays(30);

    private final ProductListingReadPort listing;
    private final SearchTermsReadPort dictionary;
    private final Clock clock;

    @Override
    @Transactional(readOnly = true)
    public List<ProductCardView> cards(List<String> codes) {
        return listing.findByCodes(codes, Instant.now(clock).minus(NEW_BADGE_PERIOD));
    }

    @Override
    @Transactional(readOnly = true)
    public Page<ProductCardView> search(ProductSearchCriteria criteria) {
        PageRequest pageRequest = PageRequest.of(criteria.page(), criteria.pageSize());
        SearchTerms terms = termsOf(criteria, dictionary);
        if (terms.matchesNothing()) {
            return new PageImpl<>(List.of(), pageRequest, 0);
        }
        Instant newSince = Instant.now(clock).minus(NEW_BADGE_PERIOD);
        long total = listing.count(criteria, terms);
        List<ProductCardView> content =
                criteria.offset() < total ? listing.findPage(criteria, terms, newSince) : List.of();
        return new PageImpl<>(content, pageRequest, total);
    }

    /** Đối chiếu chữ khách gõ với từ điển; không gõ gì thì không lọc theo chữ. */
    static SearchTerms termsOf(ProductSearchCriteria criteria, SearchTermsReadPort dictionary) {
        return criteria.q() == null
                ? SearchTerms.ANY
                : new SearchTerms(dictionary.resolve(criteria.q()));
    }
}
