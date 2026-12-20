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
                                    .containsExactly("LOW", "OUT");
                            assertThat(json)
                                    .extractingPath("$.data.colorway.price.list.amount")
                                    .isEqualTo(2_500_000);
                        });
    }

    /**
     * CAT-09: "Sắp hết" đếm cỡ khách thấy. Bốn cỡ hiện còn hàng, cỡ thứ năm đã ẩn mà còn 50 đôi:
     * phối màu vẫn là sắp hết, cỡ ẩn không được hiện.
     */
    @Test
    void hiddenSize_doesNotCountTowardsPlentyOfStock() {
        Product product =
                Product.draft("Aero Pace", ProductLine.PERFORMANCE, Gender.MEN, shoes.getId());
        Colorway black =
                product.addColorway(
                        "AP1001", "Core Black", Set.of("black"), Money.ofMinor(3_000_000, VND));
        black.addImage("https://cdn.example/ap1001/1.webp");
        for (String size : new String[] {"40", "41", "42", "43", "44"}) {
            black.addSku(new Size(size, Integer.parseInt(size) * 10));
        }
        product.publish(Instant.parse("2026-01-01T00:00:00Z"));
        product.changeSkuVisibility(black.findSku("44").orElseThrow().getId(), true);
        products.save(product);
        for (String size : new String[] {"40", "41", "42", "43"}) {
            stock.save(StockItem.of(black.findSku(size).orElseThrow().getId(), 5));
        }
        stock.save(StockItem.of(black.findSku("44").orElseThrow().getId(), 50));

        assertThat(mvc.get().uri("/api/v1/products/AP1001"))
                .hasStatusOk()
                .bodyJson()
                .satisfies(
                        json -> {
                            assertThat(json)
                                    .extractingPath("$.data.colorway.sizes[*].label")
                                    .asArray()
                                    .containsExactly("40", "41", "42", "43");
                            assertThat(json)
                                    .extractingPath("$.data.colorway.sizes[*].availability")
                                    .asArray()
                                    .containsOnly("LOW");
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
