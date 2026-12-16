package com.strideshop.catalog.domain.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.UUID;

import org.junit.jupiter.api.Test;

import com.strideshop.catalog.domain.exception.InvalidCategoryException;

class CategoryTest {

    @Test
    void root_hasNoParent_andUsesNameAsSlugAndPath() {
        Category men = Category.root(" Men ", 1);

        assertThat(men.getId()).isNotNull();
        assertThat(men.getParentId()).isNull();
        assertThat(men.isRoot()).isTrue();
        assertThat(men.getName()).isEqualTo("Men");
        assertThat(men.getSlug()).isEqualTo("men");
        assertThat(men.getPath()).isEqualTo("men");
        assertThat(men.getSortOrder()).isEqualTo(1);
    }

    @Test
    void childOf_extendsParentSlugAndPath() {
        Category men = Category.root("Men", 1);
        Category shoes = Category.childOf(men, "Shoes", 2);
        Category running = Category.childOf(shoes, "Chạy bộ", 3);

        assertThat(shoes.getParentId()).isEqualTo(men.getId());
        assertThat(shoes.isRoot()).isFalse();
        assertThat(shoes.getSlug()).isEqualTo("men-shoes");
        assertThat(shoes.getPath()).isEqualTo("men/shoes");
        assertThat(running.getSlug()).isEqualTo("men-shoes-chay-bo");
        assertThat(running.getPath()).isEqualTo("men/shoes/chay-bo");
        assertThat(running.getSortOrder()).isEqualTo(3);
    }

    @Test
    void sameNameUnderDifferentParents_getsDifferentSlugs() {
        Category menShoes = Category.childOf(Category.root("Men", 1), "Shoes", 1);
        Category womenShoes = Category.childOf(Category.root("Women", 2), "Shoes", 1);

        assertThat(menShoes.getSlug()).isNotEqualTo(womenShoes.getSlug());
    }

    @Test
    void blankName_isRejected() {
        assertThatThrownBy(() -> Category.root(" ", 1))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void nameWithoutLettersOrDigits_isRejected() {
        assertThatThrownBy(() -> Category.root("!!!", 1))
                .isInstanceOf(InvalidCategoryException.class);
    }

    @Test
    void childOf_needsParent() {
        assertThatThrownBy(() -> Category.childOf(null, "Shoes", 1))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void builder_rebuildsStoredCategory() {
        UUID id = UUID.randomUUID();
        UUID parentId = UUID.randomUUID();

        Category stored =
                Category.builder()
                        .id(id)
                        .parentId(parentId)
                        .slug("men-shoes")
                        .name("Shoes")
                        .path("men/shoes")
                        .sortOrder(2)
                        .build();

        assertThat(stored.getId()).isEqualTo(id);
        assertThat(stored.getParentId()).isEqualTo(parentId);
        assertThat(stored.getPath()).isEqualTo("men/shoes");
    }

    @Test
    void edit_changesNameOrderVisibility_butNotTheUrl() {
        Category shoes = Category.childOf(Category.root("Men", 1), "Shoes", 1);
        String slug = shoes.getSlug();
        String path = shoes.getPath();

        shoes.edit("  Footwear ", 5, true);

        assertThat(shoes.getName()).isEqualTo("Footwear");
        assertThat(shoes.getSortOrder()).isEqualTo(5);
        assertThat(shoes.isHidden()).isTrue();
        assertThat(shoes.getSlug()).isEqualTo(slug);
        assertThat(shoes.getPath()).isEqualTo(path);
    }

    @Test
    void edit_needsAName() {
        Category men = Category.root("Men", 1);

        assertThatThrownBy(() -> men.edit(" ", 1, false))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
