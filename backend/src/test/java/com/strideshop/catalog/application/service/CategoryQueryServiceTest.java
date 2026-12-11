package com.strideshop.catalog.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.strideshop.catalog.application.dto.CategoryNodeView;
import com.strideshop.catalog.application.port.driven.CategoryRepositoryPort;
import com.strideshop.catalog.domain.model.Category;

class CategoryQueryServiceTest {

    private CategoryRepositoryPort categories;
    private CategoryQueryService service;

    @BeforeEach
    void setUp() {
        categories = mock(CategoryRepositoryPort.class);
        service = new CategoryQueryService(categories);
    }

    @Test
    void getTree_nestsThreeLevels_inSortOrder() {
        Category men = Category.root("Men", 1);
        Category women = Category.root("Women", 2);
        Category menShoes = Category.childOf(men, "Shoes", 1);
        Category menClothing = Category.childOf(men, "Clothing", 2);
        Category running = Category.childOf(menShoes, "Running", 2);
        Category lifestyle = Category.childOf(menShoes, "Lifestyle", 1);
        // Repository order is arbitrary: the service must not rely on it.
        when(categories.findAll())
                .thenReturn(List.of(running, women, menClothing, lifestyle, men, menShoes));

        List<CategoryNodeView> tree = service.getTree();

        assertThat(tree).extracting(CategoryNodeView::slug).containsExactly("men", "women");
        CategoryNodeView menNode = tree.getFirst();
        assertThat(menNode.children())
                .extracting(CategoryNodeView::slug)
                .containsExactly("men-shoes", "men-clothing");
        assertThat(menNode.children().getFirst().children())
                .extracting(CategoryNodeView::path)
                .containsExactly("men/shoes/lifestyle", "men/shoes/running");
    }

    @Test
    void getTree_keepsCategoriesWithoutChildren() {
        Category kids = Category.root("Kids", 3);
        when(categories.findAll()).thenReturn(List.of(kids));

        assertThat(service.getTree())
                .singleElement()
                .satisfies(
                        node -> {
                            assertThat(node.id()).isEqualTo(kids.getId());
                            assertThat(node.name()).isEqualTo("Kids");
                            assertThat(node.children()).isEmpty();
                        });
    }

    @Test
    void getTree_breaksSortOrderTiesByName() {
        when(categories.findAll())
                .thenReturn(List.of(Category.root("Women", 1), Category.root("Kids", 1)));

        assertThat(service.getTree())
                .extracting(CategoryNodeView::name)
                .containsExactly("Kids", "Women");
    }

    @Test
    void getTree_withNoCategories_isEmpty() {
        when(categories.findAll()).thenReturn(List.of());

        assertThat(service.getTree()).isEmpty();
    }
}
