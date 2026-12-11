package com.strideshop.search.infrastructure.restapi;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.assertj.MockMvcTester;

import com.strideshop.common.application.dto.MoneyView;
import com.strideshop.search.application.dto.ProductCardView;
import com.strideshop.search.application.dto.ProductSearchCriteria;
import com.strideshop.search.application.dto.ProductSort;
import com.strideshop.search.application.port.driving.ProductSearchQueryUseCase;

@WebMvcTest(ProductSearchController.class)
class ProductSearchControllerTest {

    @Autowired MockMvcTester mvc;
    @MockitoBean ProductSearchQueryUseCase productSearch;

    private static Page<ProductCardView> emptyPage(int page, int size) {
        return new PageImpl<>(List.of(), PageRequest.of(page, size), 0);
    }

    private ProductSearchCriteria captured() {
        ArgumentCaptor<ProductSearchCriteria> captor =
                ArgumentCaptor.forClass(ProductSearchCriteria.class);
        verify(productSearch).search(captor.capture());
        return captor.getValue();
    }

    @Test
    void search_bindsEveryParam_andPageCountsFromOne() {
        when(productSearch.search(any())).thenReturn(emptyPage(1, 24));

        assertThat(
                        mvc.get()
                                .uri(
                                        "/api/v1/products?category=men-shoes&gender=MEN&line=ORIGINALS"
                                            + "&color=black,white&sport=running&size=42&size=43"
                                            + "&priceMin=1000000&priceMax=3000000&onSale=true"
                                            + "&sort=price_desc&page=2&pageSize=24"))
                .hasStatusOk()
                .bodyJson()
                .extractingPath("$.number")
                .isEqualTo(2);

        assertThat(captured())
                .isEqualTo(
                        new ProductSearchCriteria(
                                "men-shoes",
                                List.of("MEN"),
                                List.of("ORIGINALS"),
                                List.of("black", "white"),
                                List.of("running"),
                                List.of("42", "43"),
                                1_000_000L,
                                3_000_000L,
                                true,
                                ProductSort.PRICE_DESC,
                                1,
                                24));
    }

    @Test
    void search_withoutParams_usesDefaults() {
        when(productSearch.search(any())).thenReturn(emptyPage(0, 48));

        assertThat(mvc.get().uri("/api/v1/products")).hasStatusOk();

        ProductSearchCriteria criteria = captured();
        assertThat(criteria.sort()).isEqualTo(ProductSort.NEWEST);
        assertThat(criteria.pageSize()).isEqualTo(48);
        assertThat(criteria.page()).isZero();
    }

    /** Theo A1A: tham số trang ngoài khoảng thì kẹp lại, không báo lỗi. */
    @ParameterizedTest
    @CsvSource({"0, 48, 0, 48", "-3, 48, 0, 48", "1, 500, 0, 96", "1, 0, 0, 20"})
    void search_outOfRangePaging_isClamped(
            int page, int pageSize, int expectedPage, int expectedSize) {
        when(productSearch.search(any())).thenReturn(emptyPage(0, 1));

        assertThat(mvc.get().uri("/api/v1/products?page={p}&pageSize={s}", page, pageSize))
                .hasStatusOk();

        assertThat(captured().page()).isEqualTo(expectedPage);
        assertThat(captured().pageSize()).isEqualTo(expectedSize);
    }

    @Test
    void search_returnsUiPageResponse() {
        ProductCardView card =
                new ProductCardView(
                        "SAMBA1",
                        "samba",
                        "Samba",
                        "ORIGINALS",
                        "MEN",
                        "https://cdn/1.webp",
                        "https://cdn/2.webp",
                        new ProductCardView.PriceView(
                                new MoneyView(2_500_000, "VND"),
                                new MoneyView(2_000_000, "VND"),
                                20),
                        3,
                        List.of("NEW"),
                        new ProductCardView.RatingView(new BigDecimal("4.5"), 12),
                        false);
        when(productSearch.search(any()))
                .thenReturn(new PageImpl<>(List.of(card), PageRequest.of(0, 48), 1));

        var json = assertThat(mvc.get().uri("/api/v1/products")).hasStatusOk().bodyJson();

        json.extractingPath("$.number").isEqualTo(1);
        json.extractingPath("$.size").isEqualTo(48);
        json.extractingPath("$.totalElements").isEqualTo(1);
        json.extractingPath("$.totalPages").isEqualTo(1);
        json.extractingPath("$.numberOfElements").isEqualTo(1);
        json.extractingPath("$.content[0].colorwayCode").isEqualTo("SAMBA1");
        json.extractingPath("$.content[0].price.sale.amount").isEqualTo(2_000_000);
        json.extractingPath("$.content[0].price.discountPercent").isEqualTo(20);
        json.extractingPath("$.content[0].rating.count").isEqualTo(12);
        json.extractingPath("$.content[0].badges[0]").isEqualTo("NEW");
    }

    @Test
    void search_badSort_is400() {
        assertThat(mvc.get().uri("/api/v1/products?sort=abc"))
                .hasStatus(HttpStatus.BAD_REQUEST)
                .bodyJson()
                .extractingPath("$.code")
                .isEqualTo("VALIDATION_FAILED");
    }
}
