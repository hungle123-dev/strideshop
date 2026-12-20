package com.strideshop.search.application.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.strideshop.search.application.dto.FacetCountsView;
import com.strideshop.search.application.dto.ProductSearchCriteria;
import com.strideshop.search.application.dto.SearchTerms;
import com.strideshop.search.application.port.driven.FacetCountsReadPort;
import com.strideshop.search.application.port.driven.SearchTermsReadPort;
import com.strideshop.search.application.port.driving.FacetCountsUseCase;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class FacetCountsService implements FacetCountsUseCase {

    private final FacetCountsReadPort counts;
    private final SearchTermsReadPort dictionary;

    @Override
    @Transactional(readOnly = true)
    public FacetCountsView facets(ProductSearchCriteria criteria) {
        SearchTerms terms = ProductSearchQueryService.termsOf(criteria, dictionary);
        if (terms.matchesNothing()) {
            return FacetCountsView.EMPTY;
        }
        return counts.count(criteria.filtersOnly(), terms);
    }
}
