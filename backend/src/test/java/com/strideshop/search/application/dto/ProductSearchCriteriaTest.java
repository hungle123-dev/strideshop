package com.strideshop.search.application.dto;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import com.strideshop.search.domain.exception.InvalidSearchCriteriaException;

class ProductSearchCriteriaTest {

    private static ProductSearchCriteria criteria(
            List<String> genders, List<String> lines, Long min, Long max, int page, int size) {
        return new ProductSearchCriteria(
                null, null, genders, lines, null, null, null, min, max, false, null, page, size);
    }

    @Test
    void defaults_noFilters_newestFirst() {
        ProductSearchCriteria c = criteria(null, null, null, null, 0, 48);

        assertThat(c.genders()).isEmpty();
        assertThat(c.lines()).isEmpty();
        assertThat(c.colors()).isEmpty();
        assertThat(c.sports()).isEmpty();
        assertThat(c.sizes()).isEmpty();
        assertThat(c.category()).isNull();
        assertThat(c.sort()).isEqualTo(ProductSort.NEWEST);
        assertThat(c.offset()).isZero();
    }

    @Test
    void values_areNormalized() {
        ProductSearchCriteria c =
                new ProductSearchCriteria(
                        " men-shoes ",
                        "  giày chạy  ",
                        List.of("men", " Women", "MEN"),
                        List.of("performance"),
                        List.of("Black", " WHITE"),
                        List.of("Running"),
                        List.of(" 42 ", "40 2/3"),
                        null,
                        null,
                        true,
                        ProductSort.PRICE_ASC,
                        2,
                        10);

        assertThat(c.category()).isEqualTo("men-shoes");
        assertThat(c.q()).isEqualTo("giày chạy");
        assertThat(c.genders()).containsExactly("MEN", "WOMEN");
        assertThat(c.lines()).containsExactly("PERFORMANCE");
        assertThat(c.colors()).containsExactly("black", "white");
        assertThat(c.sports()).containsExactly("running");
        assertThat(c.sizes()).containsExactly("42", "40 2/3");
        assertThat(c.offset()).isEqualTo(20);
    }

    @Test
    void blankCategory_meansAll() {
        assertThat(
                        new ProductSearchCriteria(
                                        "  ", null, null, null, null, null, null, null, null, false,
                                        null, 0, 48)
                                .category())
                .isNull();
    }

    private static ProductSearchCriteria withQuery(String q) {
        return new ProductSearchCriteria(
                null, q, null, null, null, null, null, null, null, false, null, 3, 10);
    }

    @Test
    void blankQuery_meansNoTextSearch() {
        assertThat(withQuery("   ").q()).isNull();
        assertThat(withQuery(null).q()).isNull();
    }

    @Test
    void query_upToTheLimit_isAccepted_longerIsRejected() {
        String limit = "a".repeat(ProductSearchCriteria.MAX_QUERY_LENGTH);
        assertThat(withQuery(" " + limit + " ").q()).isEqualTo(limit);
        assertThatThrownBy(() -> withQuery(limit + "a"))
                .isInstanceOf(InvalidSearchCriteriaException.class)
                .hasMessageContaining("q must be at most 100");
    }

    @Test
    void filtersOnly_keepsTheFilters_dropsPagingAndSort() {
        ProductSearchCriteria c =
                new ProductSearchCriteria(
                        "men",
                        "aero",
                        List.of("MEN"),
                        List.of("PERFORMANCE"),
                        List.of("black"),
                        List.of("running"),
                        List.of("42"),
                        1L,
                        9L,
                        true,
                        ProductSort.PRICE_DESC,
                        4,
                        12);

        ProductSearchCriteria f = c.filtersOnly();

        assertThat(f)
                .isEqualTo(
                        new ProductSearchCriteria(
                                "men",
                                "aero",
                                List.of("MEN"),
                                List.of("PERFORMANCE"),
                                List.of("black"),
                                List.of("running"),
                                List.of("42"),
                                1L,
                                9L,
                                true,
                                ProductSort.NEWEST,
                                0,
                                ProductSearchCriteria.DEFAULT_PAGE_SIZE));
    }

    @ParameterizedTest(name = "page={0} size={1}")
    @CsvSource({"-1,48", "0,0", "0,97"})
    void pagingOutOfRange_isRejected(int page, int size) {
        assertThatThrownBy(() -> criteria(null, null, null, null, page, size))
                .isInstanceOf(InvalidSearchCriteriaException.class);
    }

    @Test
    void pageSizeLimits_areAccepted() {
        assertThat(criteria(null, null, null, null, 0, 1).pageSize()).isEqualTo(1);
        assertThat(criteria(null, null, null, null, 0, 96).pageSize()).isEqualTo(96);
    }

    @Test
    void unknownGenderOrLine_isRejected() {
        assertThatThrownBy(() -> criteria(List.of("ALIEN"), null, null, null, 0, 48))
                .isInstanceOf(InvalidSearchCriteriaException.class)
                .hasMessageContaining("gender");
        assertThatThrownBy(() -> criteria(null, List.of("LUXURY"), null, null, 0, 48))
                .isInstanceOf(InvalidSearchCriteriaException.class)
                .hasMessageContaining("line");
    }

    @Test
    void badPriceRange_isRejected() {
        assertThatThrownBy(() -> criteria(null, null, -1L, null, 0, 48))
                .isInstanceOf(InvalidSearchCriteriaException.class);
        assertThatThrownBy(() -> criteria(null, null, null, -1L, 0, 48))
                .isInstanceOf(InvalidSearchCriteriaException.class);
        assertThatThrownBy(() -> criteria(null, null, 5L, 1L, 0, 48))
                .isInstanceOf(InvalidSearchCriteriaException.class);
        assertThat(criteria(null, null, 5L, 5L, 0, 48).priceMax()).isEqualTo(5L);
    }

    @Test
    void sort_isParsedFromLowerCaseParam() {
        assertThat(ProductSort.fromParam("price_asc")).isEqualTo(ProductSort.PRICE_ASC);
        assertThat(ProductSort.fromParam("top_sellers")).isEqualTo(ProductSort.TOP_SELLERS);
        assertThat(ProductSort.NEWEST.param()).isEqualTo("newest");
        assertThatThrownBy(() -> ProductSort.fromParam("PRICE_ASC"))
                .isInstanceOf(InvalidSearchCriteriaException.class);
    }
}
