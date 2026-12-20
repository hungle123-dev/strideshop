package com.strideshop.search.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.data.domain.Page;

import com.strideshop.catalog.domain.model.Product;
import com.strideshop.search.application.dto.ProductCardView;
import com.strideshop.search.application.dto.ProductSearchCriteria;
import com.strideshop.search.application.dto.SearchTerms;
import com.strideshop.search.application.port.driven.ProductListingReadPort;
import com.strideshop.search.application.port.driven.SearchTermsReadPort;

class ProductSearchQueryServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-11T00:00:00Z");

    private final ProductListingReadPort listing = mock(ProductListingReadPort.class);
    private final SearchTermsReadPort dictionary = mock(SearchTermsReadPort.class);
    private final ProductSearchQueryService service =
            new ProductSearchQueryService(listing, dictionary, Clock.fixed(NOW, ZoneOffset.UTC));

    private static ProductSearchCriteria page(int page, int size) {
        return new ProductSearchCriteria(
                null, null, null, null, null, null, null, null, null, false, null, page, size);
    }

    private static ProductSearchCriteria query(String q) {
        return new ProductSearchCriteria(
                null, q, null, null, null, null, null, null, null, false, null, 0, 48);
    }

    @Test
    void search_returnsPageWithTotals_andNewSinceThirtyDaysAgo() {
        ProductSearchCriteria criteria = page(1, 2);
        ProductCardView card = mock(ProductCardView.class);
        when(listing.count(criteria, SearchTerms.ANY)).thenReturn(5L);
        when(listing.findPage(criteria, SearchTerms.ANY, Instant.parse("2026-11-11T00:00:00Z")))
                .thenReturn(List.of(card));

        Page<ProductCardView> result = service.search(criteria);

        assertThat(result.getContent()).containsExactly(card);
        assertThat(result.getNumber()).isEqualTo(1);
        assertThat(result.getSize()).isEqualTo(2);
        assertThat(result.getTotalElements()).isEqualTo(5);
        assertThat(result.getTotalPages()).isEqualTo(3);
    }

    @Test
    void search_pastTheLastPage_skipsThePageQuery() {
        ProductSearchCriteria criteria = page(3, 2);
        when(listing.count(criteria, SearchTerms.ANY)).thenReturn(6L);

        Page<ProductCardView> result = service.search(criteria);

        assertThat(result.getContent()).isEmpty();
        assertThat(result.getTotalElements()).isEqualTo(6);
        assertThat(result.getTotalPages()).isEqualTo(3);
        verify(listing, never()).findPage(any(), any(), any());
    }

    @Test
    void search_withNoResults_hasZeroPages() {
        when(listing.count(any(), any())).thenReturn(0L);

        Page<ProductCardView> result = service.search(page(0, 48));

        assertThat(result.getTotalElements()).isZero();
        assertThat(result.getTotalPages()).isZero();
    }

    @Test
    void search_withoutQuery_doesNotAskTheDictionary() {
        when(listing.count(any(), any())).thenReturn(0L);

        service.search(page(0, 48));

        verify(dictionary, never()).resolve(any());
    }

    @Test
    void search_withQuery_passesTheResolvedWordsToTheListing() {
        ProductSearchCriteria criteria = query("aero runer");
        List<List<String>> words = List.of(List.of("aero"), List.of("runner"));
        when(dictionary.resolve("aero runer")).thenReturn(words);
        when(listing.count(criteria, new SearchTerms(words))).thenReturn(1L);

        assertThat(service.search(criteria).getTotalElements()).isEqualTo(1);
    }

    @Test
    void search_whenAWordHasNoMatch_returnsEmptyWithoutQueryingTheListing() {
        ProductSearchCriteria criteria = query("aero zzzz");
        when(dictionary.resolve("aero zzzz")).thenReturn(List.of(List.of("aero"), List.of()));

        Page<ProductCardView> result = service.search(criteria);

        assertThat(result.getContent()).isEmpty();
        assertThat(result.getTotalElements()).isZero();
        verify(listing, never()).count(any(), any());
    }

    @Test
    void newBadgePeriod_matchesCatalog() {
        assertThat(ProductSearchQueryService.NEW_BADGE_PERIOD).isEqualTo(Product.NEW_BADGE_PERIOD);
    }
}
