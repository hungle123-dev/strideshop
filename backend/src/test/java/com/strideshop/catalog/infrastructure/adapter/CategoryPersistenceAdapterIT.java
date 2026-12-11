package com.strideshop.catalog.infrastructure.adapter;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.annotation.Transactional;

import com.strideshop.catalog.domain.model.Category;
import com.strideshop.support.IntegrationTest;

@IntegrationTest
@Transactional
class CategoryPersistenceAdapterIT {

    @Autowired CategoryPersistenceAdapter adapter;

    @Test
    void save_thenFind_returnsEqualCategory() {
        Category men = adapter.save(Category.root("Men", 1));
        Category shoes = adapter.save(Category.childOf(men, "Shoes", 2));

        assertThat(adapter.findBySlug("men-shoes"))
                .get()
                .usingRecursiveComparison()
                .ignoringFields("domainEvents")
                .isEqualTo(shoes);
        assertThat(adapter.findById(men.getId()))
                .get()
                .extracting(Category::isRoot)
                .isEqualTo(true);
    }

    @Test
    void find_unknown_returnsEmpty() {
        assertThat(adapter.findBySlug("nope")).isEmpty();
        assertThat(adapter.findById(UUID.randomUUID())).isEmpty();
    }
}
