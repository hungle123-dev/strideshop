package com.strideshop.catalog.infrastructure.restapi;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.transaction.annotation.Transactional;

import com.strideshop.catalog.domain.model.Category;
import com.strideshop.catalog.infrastructure.adapter.CategoryPersistenceAdapter;
import com.strideshop.support.IntegrationTest;

/** CAT-03 end to end: categories stored in PostgreSQL come back as a nested tree over HTTP. */
@IntegrationTest
@Transactional
class CategoryTreeIT {

    @Autowired MockMvcTester mvc;
    @Autowired CategoryPersistenceAdapter categories;

    @Test
    void tree_returnsStoredCategoriesNested() {
        Category men = categories.save(Category.root("Men", 1));
        Category shoes = categories.save(Category.childOf(men, "Shoes", 1));
        categories.save(Category.childOf(shoes, "Running", 1));
        categories.save(Category.root("Kids", 2));

        assertThat(mvc.get().uri("/api/v1/categories/tree"))
                .hasStatusOk()
                .hasHeader(HttpHeaders.CACHE_CONTROL, "max-age=300, public")
                .bodyJson()
                .satisfies(
                        json -> {
                            assertThat(json)
                                    .extractingPath("$.data[*].slug")
                                    .asArray()
                                    .containsExactly("men", "kids");
                            assertThat(json)
                                    .extractingPath("$.data[0].children[0].children[0].slug")
                                    .isEqualTo("men-shoes-running");
                            assertThat(json)
                                    .extractingPath("$.data[1].children")
                                    .asArray()
                                    .isEmpty();
                        });
    }
}
