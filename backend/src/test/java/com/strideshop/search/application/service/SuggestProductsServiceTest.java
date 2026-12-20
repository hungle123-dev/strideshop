package com.strideshop.search.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

import com.strideshop.search.application.dto.ProductSuggestionView;
import com.strideshop.search.application.port.driven.ProductSuggestionReadPort;
import com.strideshop.search.domain.exception.InvalidSearchCriteriaException;

class SuggestProductsServiceTest {

    private final ProductSuggestionReadPort port = mock(ProductSuggestionReadPort.class);
    private final SuggestProductsService service = new SuggestProductsService(port);

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"", "   ", "a", " a "})
    void underTwoCharacters_suggestsNothing_withoutQuerying(String q) {
        assertThat(service.suggest(q)).isEmpty();
        verify(port, never()).suggest(anyString(), anyInt());
    }

    @Test
    void fromTwoCharacters_asksForEight_trimmed() {
        ProductSuggestionView one = mock(ProductSuggestionView.class);
        when(port.suggest("ae", 8)).thenReturn(List.of(one));

        assertThat(service.suggest("  ae ")).containsExactly(one);
    }

    @Test
    void longerThanTheSearchLimit_isRejected() {
        assertThat(service.suggest("a".repeat(100))).isEmpty();
        assertThatThrownBy(() -> service.suggest("a".repeat(101)))
                .isInstanceOf(InvalidSearchCriteriaException.class)
                .hasMessageContaining("q must be at most 100");
    }
}
