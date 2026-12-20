package com.strideshop.search.application.dto;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

class SearchTermsTest {

    @Test
    void any_filtersNothing() {
        assertThat(SearchTerms.ANY.isAny()).isTrue();
        assertThat(SearchTerms.ANY.matchesNothing()).isFalse();
    }

    @Test
    void everyWordWithAChoice_canMatch() {
        SearchTerms terms = new SearchTerms(List.of(List.of("aero"), List.of("runner")));

        assertThat(terms.isAny()).isFalse();
        assertThat(terms.matchesNothing()).isFalse();
    }

    @Test
    void noWordAtAll_orAWordWithoutChoices_matchesNothing() {
        assertThat(new SearchTerms(List.of()).matchesNothing()).isTrue();
        assertThat(new SearchTerms(List.of(List.of("aero"), List.of())).matchesNothing()).isTrue();
    }

    @Test
    void words_areCopied() {
        List<String> choices = new ArrayList<>(List.of("aero"));
        SearchTerms terms = new SearchTerms(List.of(choices));
        choices.add("later");

        assertThat(terms.words()).containsExactly(List.of("aero"));
        assertThatThrownBy(() -> terms.words().get(0).add("x"))
                .isInstanceOf(UnsupportedOperationException.class);
    }
}
