package com.strideshop.catalog.infrastructure.restapi;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.HttpStatus;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.assertj.MockMvcTester;

import com.strideshop.catalog.application.dto.ProductDetailView;
import com.strideshop.catalog.application.dto.ProductDetailView.ColorwayDetail;
import com.strideshop.catalog.application.dto.ProductDetailView.PriceView;
import com.strideshop.catalog.application.dto.ProductDetailView.SizeView;
import com.strideshop.catalog.application.port.driving.ProductQueryUseCase;
import com.strideshop.catalog.domain.exception.ProductNotFoundException;
import com.strideshop.common.application.dto.MoneyView;

@WebMvcTest(ProductController.class)
class ProductControllerTest {

    @Autowired MockMvcTester mvc;
    @MockitoBean ProductQueryUseCase productQuery;

    @Test
    void detail_returnsProductJson() {
        UUID skuId = UUID.randomUUID();
        when(productQuery.getByColorwayCode("TC75806"))
                .thenReturn(
                        new ProductDetailView(
                                "mesa-classic",
                                "Mesa Classic",
                                null,
                                "HERITAGE",
                                "UNISEX",
                                UUID.randomUUID(),
                                Map.of(),
                                new ColorwayDetail(
                                        "TC75806",
                                        "Arctic White",
                                        List.of(),
                                        new PriceView(
                                                new MoneyView(2_500_000, "VND"),
                                                new MoneyView(2_000_000, "VND"),
                                                20),
                                        List.of("NEW"),
                                        List.of(new SizeView(skuId, "42", "IN_STOCK"))),
                                List.of()));

        assertThat(mvc.get().uri("/api/v1/products/TC75806"))
                .hasStatusOk()
                .bodyJson()
                .satisfies(
                        json -> {
                            assertThat(json)
                                    .extractingPath("$.data.productSlug")
                                    .isEqualTo("mesa-classic");
                            assertThat(json)
                                    .extractingPath("$.data.colorway.price.sale.amount")
                                    .isEqualTo(2_000_000);
                            assertThat(json)
                                    .extractingPath("$.data.colorway.price.discountPercent")
                                    .isEqualTo(20);
                            assertThat(json)
                                    .extractingPath("$.data.colorway.sizes[0].availability")
                                    .isEqualTo("IN_STOCK");
                        });
    }

    @Test
    void detail_unknownCode_returns404WithCode() {
        when(productQuery.getByColorwayCode("ZZZZ99"))
                .thenThrow(new ProductNotFoundException("ZZZZ99"));

        assertThat(mvc.get().uri("/api/v1/products/ZZZZ99"))
                .hasStatus(HttpStatus.NOT_FOUND)
                .bodyJson()
                .extractingPath("$.code")
                .isEqualTo("PRODUCT_NOT_FOUND");
    }
}
