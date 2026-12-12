package com.strideshop.catalog.infrastructure.restapi;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.Currency;
import java.util.Set;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.transaction.annotation.Transactional;

import com.strideshop.catalog.domain.model.Category;
import com.strideshop.catalog.domain.model.Colorway;
import com.strideshop.catalog.domain.model.Gender;
import com.strideshop.catalog.domain.model.Product;
import com.strideshop.catalog.domain.model.ProductLine;
import com.strideshop.catalog.domain.model.Size;
import com.strideshop.catalog.infrastructure.adapter.CategoryPersistenceAdapter;
import com.strideshop.catalog.infrastructure.adapter.ProductPersistenceAdapter;
import com.strideshop.common.domain.model.Money;
import com.strideshop.inventory.domain.model.StockItem;
import com.strideshop.inventory.infrastructure.adapter.StockItemPersistenceAdapter;
import com.strideshop.support.IntegrationTest;

/** CAT-04 end to end: product from catalog tables plus stock from inventory, over HTTP. */
@IntegrationTest
@Transactional
class ProductDetailIT {

    private static final Currency VND = Currency.getInstance("VND");

    @Autowired MockMvcTester mvc;
    @Autowired CategoryPersistenceAdapter categories;
    @Autowired ProductPersistenceAdapter products;
    @Autowired StockItemPersistenceAdapter stock;

    private Category shoes;

    @BeforeEach
    void category() {
        shoes =
                categories.save(
                        Category.childOf(categories.save(Category.root("Men", 1)), "Shoes", 1));
    }

    @Test
    void publishedProduct_showsSizesWithStock() {
        Product product =
                Product.draft("Mesa Classic", ProductLine.HERITAGE, Gender.UNISEX, shoes.getId());
        Colorway white =
                product.addColorway(
                        "TC75806", "Arctic White", Set.of("white"), Money.ofMinor(2_500_000, VND));
        white.addImage("https://cdn.example/tc75806/1.webp");
        white.addSku(new Size("41", 410));
        white.addSku(new Size("40", 400));
        product.publish(Instant.parse("2026-01-01T00:00:00Z"));
        products.save(product);
        stock.save(StockItem.of(white.findSku("40").orElseThrow().getId(), 3));
        // Size 41 has no stock row at all: shown as OUT.

        assertThat(mvc.get().uri("/api/v1/products/TC75806"))
                .hasStatusOk()
                .bodyJson()
                .satisfies(
                        json -> {
                            assertThat(json)
                                    .extractingPath("$.data.name")
                                    .isEqualTo("Mesa Classic");
                            assertThat(json)
                                    .extractingPath("$.data.colorway.sizes[*].label")
                                    .asArray()
                                    .containsExactly("40", "41");
                            assertThat(json)
                                    .extractingPath("$.data.colorway.sizes[*].availability")
                                    .asArray()
                                    .containsExactly("IN_STOCK", "OUT");
                            assertThat(json)
                                    .extractingPath("$.data.colorway.price.list.amount")
                                    .isEqualTo(2_500_000);
                        });
    }

    @Test
    void draftProduct_isNotFound() {
        Product draft =
                Product.draft("Lynx Court", ProductLine.HERITAGE, Gender.MEN, shoes.getId());
        draft.addColorway("IG0001", "Blue", Set.of("blue"), Money.ofMinor(2_000_000, VND));
        products.save(draft);

        assertThat(mvc.get().uri("/api/v1/products/IG0001"))
                .hasStatus(HttpStatus.NOT_FOUND)
                .bodyJson()
                .extractingPath("$.code")
                .isEqualTo("PRODUCT_NOT_FOUND");
    }
}
