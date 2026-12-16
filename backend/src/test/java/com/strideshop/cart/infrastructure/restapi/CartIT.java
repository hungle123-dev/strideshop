package com.strideshop.cart.infrastructure.restapi;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.Currency;
import java.util.Set;
import java.util.UUID;

import jakarta.persistence.EntityManager;
import jakarta.servlet.http.Cookie;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;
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

/**
 * CART-01 end to end on PostgreSQL: cookie flow (FR-CART-03), limit 1–5 (FR-CART-01, BD-03, BD-06),
 * count (FR-CART-06), errors as problem+json. Names and prices come from the catalog.
 */
@IntegrationTest
@Transactional
class CartIT {

    private static final Currency VND = Currency.getInstance("VND");

    @Autowired MockMvcTester mvc;
    @Autowired CategoryPersistenceAdapter categories;
    @Autowired ProductPersistenceAdapter products;
    @Autowired StockItemPersistenceAdapter stockItems;
    @Autowired EntityManager entityManager;

    private UUID size42;
    private UUID size43;
    private UUID soldOut;
    private UUID draftSku;

    @BeforeEach
    void catalog() {
        Category shoes =
                categories.save(
                        Category.childOf(categories.save(Category.root("Men", 1)), "Shoes", 1));
        Product evo =
                Product.draft("Evo Runner", ProductLine.PERFORMANCE, Gender.MEN, shoes.getId());
        Colorway black =
                evo.addColorway(
                        "EVO1", "Midnight Black", Set.of("black"), Money.ofMinor(3_500_000, VND));
        black.changePrice(Money.ofMinor(3_500_000, VND), Money.ofMinor(2_800_000, VND));
        black.addImage("https://cdn.example/EVO1/1.webp");
        size42 = black.addSku(new Size("42", 420)).getId();
        size43 = black.addSku(new Size("43", 430)).getId();
        soldOut = black.addSku(new Size("44", 440)).getId();
        evo.publish(Instant.parse("2026-01-01T00:00:00Z"));
        products.save(evo);

        Product draft = Product.draft("Secret Shoe", ProductLine.OTHER, Gender.MEN, shoes.getId());
        draftSku =
                draft.addColorway("SEC1", "Grey", Set.of("grey"), Money.ofMinor(1_000_000, VND))
                        .addSku(new Size("42", 420))
                        .getId();
        products.save(draft);
        stockItems.save(StockItem.of(size42, 10));
        stockItems.save(StockItem.of(size43, 10));
        stockItems.save(StockItem.of(soldOut, 0));
        // SKU lookup (SkuSummaryJdbcAdapter) reads with JDBC: JPA writes must reach the DB first
        entityManager.flush();
    }

    @Test
    void firstAdd_setsCookie_laterRequestsReuseCart() {
        MvcTestResult first = add(null, size42, 1);
        assertThat(first).hasStatusOk();
        Cookie cookie = first.getResponse().getCookie("cart_id");
        assertThat(cookie).isNotNull();
        assertThat(cookie.isHttpOnly()).isTrue();
        assertThat(cookie.getMaxAge()).isEqualTo(30 * 24 * 3600);

        MvcTestResult second = add(cookie, size42, 2);
        assertThat(second.getResponse().getCookie("cart_id").getValue())
                .isEqualTo(cookie.getValue());
        add(cookie, size43, 1);

        assertThat(mvc.get().uri("/api/v1/cart").cookie(cookie))
                .hasStatusOk()
                .bodyJson()
                .satisfies(
                        json -> {
                            assertThat(json)
                                    .extractingPath("$.data.lines[*].sizeLabel")
                                    .asArray()
                                    .containsExactly("42", "43");
                            assertThat(json)
                                    .extractingPath("$.data.lines[0].quantity")
                                    .isEqualTo(3);
                            assertThat(json)
                                    .extractingPath("$.data.lines[0].productName")
                                    .isEqualTo("Evo Runner");
                            assertThat(json)
                                    .extractingPath("$.data.lines[0].colorName")
                                    .isEqualTo("Midnight Black");
                            assertThat(json)
                                    .extractingPath("$.data.lines[0].unitPrice.amount")
                                    .isEqualTo(2_800_000);
                            assertThat(json)
                                    .extractingPath("$.data.lines[0].listPrice.amount")
                                    .isEqualTo(3_500_000);
                            assertThat(json)
                                    .extractingPath("$.data.subtotal.amount")
                                    .isEqualTo(4 * 2_800_000);
                        });
        assertThat(mvc.get().uri("/api/v1/cart/count").cookie(cookie))
                .bodyJson()
                .extractingPath("$.data.count")
                .isEqualTo(4);
    }

    /** Quantity already in the cart + quantity added → status (BD-06: over 5 is 409, cart kept). */
    @ParameterizedTest(name = "{0} in cart + {1} → {2}")
    @CsvSource({"0, 1, 200", "0, 5, 200", "3, 2, 200", "4, 2, 409", "5, 1, 409"})
    void add_limitPerSku(int inCart, int adding, int status) {
        Cookie cookie = null;
        if (inCart > 0) {
            cookie = add(null, size42, inCart).getResponse().getCookie("cart_id");
        }

        MvcTestResult result = add(cookie, size42, adding);

        assertThat(result).hasStatus(status);
        if (status == 409) {
            assertThat(result)
                    .bodyJson()
                    .extractingPath("$.code")
                    .isEqualTo("CART_LINE_LIMIT_EXCEEDED");
            assertThat(mvc.get().uri("/api/v1/cart/count").cookie(cookie))
                    .bodyJson()
                    .extractingPath("$.data.count")
                    .isEqualTo(inCart);
        }
    }

    @ParameterizedTest(name = "PATCH quantity {0} → {1}")
    @CsvSource({"1, 200", "5, 200", "0, 400", "6, 400"})
    void change_quantityMustBe1To5(int quantity, int status) {
        Cookie cookie = add(null, size42, 2).getResponse().getCookie("cart_id");

        assertThat(
                        mvc.patch()
                                .uri("/api/v1/cart/items/" + size42)
                                .cookie(cookie)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{\"quantity\":" + quantity + "}"))
                .hasStatus(status);
    }

    @Test
    void add_unpublishedOrUnknownSku_is404() {
        for (UUID sku : new UUID[] {draftSku, UUID.randomUUID()}) {
            assertThat(add(null, sku, 1))
                    .hasStatus(HttpStatus.NOT_FOUND)
                    .hasContentType(MediaType.APPLICATION_PROBLEM_JSON)
                    .bodyJson()
                    .extractingPath("$.code")
                    .isEqualTo("SKU_NOT_FOUND");
        }
    }

    @Test
    void add_soldOutSku_is409OutOfStock() {
        assertThat(add(null, soldOut, 1))
                .hasStatus(HttpStatus.CONFLICT)
                .hasContentType(MediaType.APPLICATION_PROBLEM_JSON)
                .bodyJson()
                .extractingPath("$.code")
                .isEqualTo("OUT_OF_STOCK");
    }

    @Test
    void remove_deletesLine_missingLineIs404() {
        Cookie cookie = add(null, size42, 1).getResponse().getCookie("cart_id");
        add(cookie, size43, 1);

        assertThat(mvc.delete().uri("/api/v1/cart/items/" + size42).cookie(cookie))
                .hasStatusOk()
                .bodyJson()
                .extractingPath("$.data.lines[*].sizeLabel")
                .asArray()
                .containsExactly("43");
        assertThat(mvc.delete().uri("/api/v1/cart/items/" + size42).cookie(cookie))
                .hasStatus(HttpStatus.NOT_FOUND)
                .bodyJson()
                .extractingPath("$.code")
                .isEqualTo("CART_ITEM_NOT_FOUND");
    }

    @Test
    void unknownOrMalformedCookie_isEmptyCart() {
        for (String value : new String[] {UUID.randomUUID().toString(), "garbage"}) {
            Cookie cookie = new Cookie("cart_id", value);
            assertThat(mvc.get().uri("/api/v1/cart").cookie(cookie))
                    .hasStatusOk()
                    .bodyJson()
                    .extractingPath("$.data.totalQuantity")
                    .isEqualTo(0);
            assertThat(mvc.get().uri("/api/v1/cart/count").cookie(cookie))
                    .bodyJson()
                    .extractingPath("$.data.count")
                    .isEqualTo(0);
        }
    }

    @Test
    void stockRunsLowAfterAdding_cartFlagsTheLine_untilTheQuantityFits() {
        Cookie cookie = add(null, size42, 3).getResponse().getCookie("cart_id");
        add(cookie, size43, 1);
        // Others bought in the meantime: 2 of size 42 left, size 43 gone
        takeStock(size42, -8);
        takeStock(size43, -10);

        assertThat(mvc.get().uri("/api/v1/cart").cookie(cookie))
                .hasStatusOk()
                .bodyJson()
                .extractingPath("$.data.lines[*].stock")
                .asArray()
                .containsExactly("SHORT", "OUT");

        assertThat(
                        mvc.patch()
                                .uri("/api/v1/cart/items/" + size42)
                                .cookie(cookie)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{\"quantity\":2}"))
                .hasStatusOk()
                .bodyJson()
                .extractingPath("$.data.lines[0].stock")
                .isEqualTo("IN_STOCK");
    }

    private void takeStock(UUID skuId, int delta) {
        StockItem item = stockItems.findBySkuId(skuId).orElseThrow();
        stockItems.save(
                StockItem.builder()
                        .skuId(skuId)
                        .onHand(item.getOnHand() + delta)
                        .reserved(item.getReserved())
                        .build());
        entityManager.flush();
    }

    private MvcTestResult add(Cookie cookie, UUID skuId, int quantity) {
        var request =
                mvc.post()
                        .uri("/api/v1/cart/items")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"skuId\":\"" + skuId + "\",\"quantity\":" + quantity + "}");
        if (cookie != null) {
            request = request.cookie(cookie);
        }
        return request.exchange();
    }
}
