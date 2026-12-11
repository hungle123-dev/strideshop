package com.strideshop.catalog.infrastructure.restapi;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.HttpHeaders;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.assertj.MockMvcTester;

import com.strideshop.catalog.application.dto.CategoryNodeView;
import com.strideshop.catalog.application.port.driving.CategoryQueryUseCase;

@WebMvcTest(CategoryController.class)
class CategoryControllerTest {

    @Autowired MockMvcTester mvc;
    @MockitoBean CategoryQueryUseCase categoryQuery;

    @Test
    void tree_returnsNestedNodes_cachedFiveMinutes() {
        CategoryNodeView shoes =
                new CategoryNodeView(
                        UUID.randomUUID(), "men-shoes", "Shoes", "men/shoes", List.of());
        when(categoryQuery.getTree())
                .thenReturn(
                        List.of(
                                new CategoryNodeView(
                                        UUID.randomUUID(), "men", "Men", "men", List.of(shoes))));

        assertThat(mvc.get().uri("/api/v1/categories/tree"))
                .hasStatusOk()
                .hasHeader(HttpHeaders.CACHE_CONTROL, "max-age=300, public")
                .bodyJson()
                .satisfies(
                        json -> {
                            assertThat(json).extractingPath("$.data[0].slug").isEqualTo("men");
                            assertThat(json)
                                    .extractingPath("$.data[0].children[0].path")
                                    .isEqualTo("men/shoes");
                            assertThat(json)
                                    .extractingPath("$.data[0].children[0].children")
                                    .asArray()
                                    .isEmpty();
                        });
    }
}
