package com.strideshop.search.infrastructure.restapi;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.HttpStatus;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.assertj.MockMvcTester;

import com.strideshop.common.application.dto.MoneyView;
import com.strideshop.search.application.dto.ProductCardView.PriceView;
import com.strideshop.search.application.dto.ProductSuggestionView;
import com.strideshop.search.application.port.driving.SuggestProductsUseCase;
import com.strideshop.search.domain.exception.InvalidSearchCriteriaException;

@WebMvcTest(SearchSuggestionController.class)
class SearchSuggestionControllerTest {

    @Autowired MockMvcTester mvc;
    @MockitoBean SuggestProductsUseCase suggestProducts;

    @Test
    void suggestions_returnsDataList() {
        when(suggestProducts.suggest("aero"))
                .thenReturn(
                        List.of(
                                new ProductSuggestionView(
                                        "AER1",
                                        "aero-runner",
                                        "Aero Runner",
                                        "Core Black",
                                        "https://cdn/1.webp",
                                        new PriceView(
                                                new MoneyView(3_000_000, "VND"),
                                                new MoneyView(2_400_000, "VND"),
                                                20))));

        var json =
                assertThat(mvc.get().uri("/api/v1/search/suggestions?q=aero"))
                        .hasStatusOk()
                        .bodyJson();

        json.extractingPath("$.data[0].colorwayCode").isEqualTo("AER1");
        json.extractingPath("$.data[0].productSlug").isEqualTo("aero-runner");
        json.extractingPath("$.data[0].colorName").isEqualTo("Core Black");
        json.extractingPath("$.data[0].price.sale.amount").isEqualTo(2_400_000);
    }

    @Test
    void suggestions_withoutQ_passesEmpty() {
        when(suggestProducts.suggest("")).thenReturn(List.of());

        assertThat(mvc.get().uri("/api/v1/search/suggestions"))
                .hasStatusOk()
                .bodyJson()
                .extractingPath("$.data")
                .asArray()
                .isEmpty();
    }

    @Test
    void suggestions_tooLong_is400() {
        when(suggestProducts.suggest("x"))
                .thenThrow(new InvalidSearchCriteriaException("q must be at most 100 characters"));

        assertThat(mvc.get().uri("/api/v1/search/suggestions?q=x"))
                .hasStatus(HttpStatus.BAD_REQUEST)
                .bodyJson()
                .extractingPath("$.code")
                .isEqualTo("VALIDATION_FAILED");
    }
}
