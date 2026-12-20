package com.strideshop.search.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;

import org.junit.jupiter.api.Test;

import com.strideshop.search.application.dto.FacetCountsView;
import com.strideshop.search.application.dto.FacetCountsView.FacetValue;
import com.strideshop.search.application.dto.ProductSearchCriteria;
import com.strideshop.search.application.dto.ProductSort;
import com.strideshop.search.application.dto.SearchTerms;
import com.strideshop.search.application.port.driven.FacetCountsReadPort;
import com.strideshop.search.application.port.driven.SearchTermsReadPort;

class FacetCountsServiceTest {

    private final FacetCountsReadPort counts = mock(FacetCountsReadPort.class);
    private final SearchTermsReadPort dictionary = mock(SearchTermsReadPort.class);
    private final FacetCountsService service = new FacetCountsService(counts, dictionary);

    private static final FacetCountsView SOME =
            new FacetCountsView(
                    List.of(new FacetValue("MEN", 1)), List.of(), List.of(), List.of(), List.of());

    private static ProductSearchCriteria criteria(String q, ProductSort sort, int page) {
        return new ProductSearchCriteria(
                "men", q, null, null, null, null, null, null, null, false, sort, page, 12);
    }

    @Test
    void withoutQuery_countsTheFilters_withoutPagingOrSort() {
        ProductSearchCriteria criteria = criteria(null, ProductSort.PRICE_ASC, 3);
        when(counts.count(criteria.filtersOnly(), SearchTerms.ANY)).thenReturn(SOME);

        assertThat(service.facets(criteria)).isEqualTo(SOME);
        verify(dictionary, never()).resolve(any());
    }

    @Test
    void withQuery_countsTheResolvedWords() {
        List<List<String>> words = List.of(List.of("aero"));
        when(dictionary.resolve("aero")).thenReturn(words);
        ProductSearchCriteria criteria = criteria("aero", null, 0);
        when(counts.count(criteria.filtersOnly(), new SearchTerms(words))).thenReturn(SOME);

        assertThat(service.facets(criteria)).isEqualTo(SOME);
    }

    @Test
    void aWordWithoutMatch_givesEmptyCounts_withoutQuerying() {
        when(dictionary.resolve("zzzz")).thenReturn(List.of(List.of()));

        assertThat(service.facets(criteria("zzzz", null, 0))).isEqualTo(FacetCountsView.EMPTY);
        verify(counts, never()).count(any(), any());
    }
}
