package com.strideshop.search.infrastructure.adapter;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.Test;

import com.strideshop.search.application.dto.SearchTerms;

class TsQueryTest {

    @Test
    void wordsAreAnded_choicesOfOneWordAreOred() {
        SearchTerms terms = new SearchTerms(List.of(List.of("aero"), List.of("runner", "runners")));

        assertThat(TsQuery.of(terms)).isEqualTo("('aero') & ('runner' | 'runners')");
    }

    @Test
    void quotesAndBackslashes_areEscaped_soTheyStayPartOfTheWord() {
        SearchTerms terms = new SearchTerms(List.of(List.of("o'neil"), List.of("a\\b")));

        assertThat(TsQuery.of(terms)).isEqualTo("('o''neil') & ('a\\\\b')");
    }
}
