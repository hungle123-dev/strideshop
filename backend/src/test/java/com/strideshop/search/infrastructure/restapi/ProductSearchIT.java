package com.strideshop.search.infrastructure.restapi;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.UnsupportedEncodingException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Currency;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import jakarta.persistence.EntityManager;

import org.assertj.core.api.ListAssert;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;
import org.springframework.transaction.annotation.Transactional;

import com.jayway.jsonpath.JsonPath;
import com.strideshop.catalog.domain.model.Badge;
import com.strideshop.catalog.domain.model.Category;
import com.strideshop.catalog.domain.model.Colorway;
import com.strideshop.catalog.domain.model.Gender;
import com.strideshop.catalog.domain.model.Product;
import com.strideshop.catalog.domain.model.ProductLine;
import com.strideshop.catalog.domain.model.Size;
import com.strideshop.catalog.domain.model.Sku;
import com.strideshop.catalog.infrastructure.adapter.CategoryPersistenceAdapter;
import com.strideshop.catalog.infrastructure.adapter.ProductPersistenceAdapter;
import com.strideshop.common.domain.model.Money;
import com.strideshop.inventory.domain.model.StockItem;
import com.strideshop.inventory.infrastructure.adapter.StockItemPersistenceAdapter;
import com.strideshop.support.IntegrationTest;

/**
 * CAT-05 / CAT-06 end to end on a small fixed catalog: one row per filter and per sort
 * (FR-SRCH-01..03).
 *
 * <pre>
 * Men › Shoes                Samba OG   ORIGINALS  lifestyle  released 100 days ago
 *   SAMBA1 black  2.5M          size 42 in stock                  sold 50
 *   SAMBA2 white  2.4M          size 42 OUT, size 43 in stock     sold 10
 * Men › Shoes › Running      Evo Runner PERFORMANCE running   released 5 days ago (NEW)
 *   EVO1 black+red 3.5M→2.8M    size 42 in stock                  sold 200
 * Women › Shoes              Lux Flat   SPORTSWEAR lifestyle  released 50 days ago
 *   LUX1 pink     1.2M          size 38 in stock                  sold 5
 *   LUX2 white    1.3M          size 38 OUT (sold out)            sold 1
 * Men › Shoes                Hidden (DRAFT) HID1 black: never listed
 * </pre>
 */
@IntegrationTest
@Transactional
class ProductSearchIT {

    private static final Currency VND = Currency.getInstance("VND");

    @Autowired MockMvcTester mvc;
    @Autowired CategoryPersistenceAdapter categories;
    @Autowired ProductPersistenceAdapter products;
    @Autowired StockItemPersistenceAdapter stock;
    @Autowired JdbcClient jdbc;
    @Autowired Clock clock;

    /**
     * The test runs in one rolled-back transaction: JPA keeps inserts in memory until a flush, and
     * the PLP reads with plain SQL, so flush before every SQL statement.
     */
    @Autowired EntityManager entityManager;

    /** sold_count is not mapped by JPA: written with SQL once the colorway rows exist. */
    private final Map<String, Integer> soldByCode = new HashMap<>();

    @BeforeEach
    void catalog() {
        Category men = categories.save(Category.root("Men", 1));
        Category menShoes = categories.save(Category.childOf(men, "Shoes", 1));
        Category running = categories.save(Category.childOf(menShoes, "Running", 1));
        Category women = categories.save(Category.root("Women", 2));
        Category womenShoes = categories.save(Category.childOf(women, "Shoes", 1));

        Product samba =
                product("Samba OG", ProductLine.ORIGINALS, Gender.MEN, menShoes, "lifestyle");
        colorway(samba, "SAMBA1", Set.of("black"), 2_500_000, null, 50, "42", 2);
        Colorway samba2 = colorway(samba, "SAMBA2", Set.of("white"), 2_400_000, null, 10, "42", 0);
        stock.save(StockItem.of(samba2.addSku(new Size("43", 430)).getId(), 4));
        publishAndSave(samba, 100);

        Product evo =
                product("Evo Runner", ProductLine.PERFORMANCE, Gender.MEN, running, "running");
        Colorway evo1 =
                colorway(evo, "EVO1", Set.of("black", "red"), 3_500_000, 2_800_000L, 200, "42", 1);
        evo1.addImage("https://cdn.example/EVO1/2.webp");
        evo1.addBadge(Badge.BEST_SELLER);
        publishAndSave(evo, 5);

        Product lux =
                product("Lux Flat", ProductLine.SPORTSWEAR, Gender.WOMEN, womenShoes, "lifestyle");
        colorway(lux, "LUX1", Set.of("pink"), 1_200_000, null, 5, "38", 3);
        colorway(lux, "LUX2", Set.of("white"), 1_300_000, null, 1, "38", 0);
        publishAndSave(lux, 50);

        Product hidden = product("Hidden", ProductLine.OTHER, Gender.MEN, menShoes, "lifestyle");
        colorway(hidden, "HID1", Set.of("black"), 1_000_000, null, 999, "42", 9);
        products.save(hidden); // stays DRAFT
        entityManager.flush();
        writeSoldCounts();
    }

    @ParameterizedTest(name = "{0} -> {1}")
    @CsvSource(
            delimiter = '|',
            value = {
                "''                                        | SAMBA1,SAMBA2,EVO1,LUX1,LUX2",
                "category=men-shoes                        | SAMBA1,SAMBA2,EVO1",
                "category=men                              | SAMBA1,SAMBA2,EVO1",
                "category=men-shoes-running                | EVO1",
                "category=nope                             | ''",
                "gender=WOMEN                              | LUX1,LUX2",
                "gender=men,women                          | SAMBA1,SAMBA2,EVO1,LUX1,LUX2",
                "line=PERFORMANCE                          | EVO1",
                "line=ORIGINALS,SPORTSWEAR                 | SAMBA1,SAMBA2,LUX1,LUX2",
                "color=black                               | SAMBA1,EVO1",
                "color=black,pink                          | SAMBA1,EVO1,LUX1",
                "color=red                                 | EVO1",
                "sport=running                             | EVO1",
                "sport=lifestyle,running                   | SAMBA1,SAMBA2,EVO1,LUX1,LUX2",
                "priceMin=2000000&priceMax=2500000         | SAMBA1,SAMBA2",
                "priceMin=2600000&priceMax=2800000         | EVO1",
                "priceMax=1200000                          | LUX1",
                "onSale=true                               | EVO1",
                "size=42                                   | SAMBA1,EVO1",
                "size=43                                   | SAMBA2",
                "size=42,38                                | SAMBA1,EVO1,LUX1",
                "size=99                                   | ''",
                "gender=MEN&color=black&onSale=false       | SAMBA1,EVO1",
            })
    void filter_returnsMatchingPublishedColorways(String query, String expected) {
        codes("/api/v1/products?pageSize=96&" + query)
                .containsExactlyInAnyOrderElementsOf(split(expected));
    }

    @ParameterizedTest(name = "{0}")
    @CsvSource({
        "price_asc,   LUX1;LUX2;SAMBA2;SAMBA1;EVO1",
        "price_desc,  EVO1;SAMBA1;SAMBA2;LUX2;LUX1",
        "top_sellers, EVO1;SAMBA1;SAMBA2;LUX1;LUX2",
    })
    void sort_ordersCards(String sort, String expected) {
        codes("/api/v1/products?sort=" + sort)
                .containsExactlyElementsOf(List.of(expected.split(";")));
    }

    @Test
    void newest_putsLatestReleaseFirst() {
        List<String> codes = codeList("/api/v1/products?sort=newest");

        assertThat(codes.subList(0, 1)).containsExactly("EVO1");
        assertThat(codes.subList(1, 3)).containsExactlyInAnyOrder("LUX1", "LUX2");
        assertThat(codes.subList(3, 5)).containsExactlyInAnyOrder("SAMBA1", "SAMBA2");
    }

    /** Gherkin "Lọc kết hợp size và màu" (02 §5.2). */
    @Test
    void sizeAndColor_listOnlyColorwaysInStockAtThatSize() {
        codes("/api/v1/products?category=men-shoes&size=42&color=black,white")
                .contains("SAMBA1")
                .doesNotContain("SAMBA2");
    }

    @Test
    void pages_areStableAndCounted() {
        String url = "/api/v1/products?sort=price_asc&pageSize=2&page=";

        assertThat(codeList(url + 1)).containsExactly("LUX1", "LUX2");
        assertThat(codeList(url + 2)).containsExactly("SAMBA2", "SAMBA1");
        assertThat(codeList(url + 3)).containsExactly("EVO1");
        assertThat(codeList(url + 4)).isEmpty();
        assertThat(mvc.get().uri(url + 2))
                .bodyJson()
                .satisfies(
                        json -> {
                            assertThat(json).extractingPath("$.number").isEqualTo(2);
                            assertThat(json).extractingPath("$.size").isEqualTo(2);
                            assertThat(json).extractingPath("$.totalElements").isEqualTo(5);
                            assertThat(json).extractingPath("$.totalPages").isEqualTo(3);
                            assertThat(json).extractingPath("$.numberOfElements").isEqualTo(2);
                        });
    }

    @Test
    void card_carriesPriceBadgesRatingAndStock() {
        assertThat(mvc.get().uri("/api/v1/products?category=men-shoes-running"))
                .hasStatusOk()
                .bodyJson()
                .satisfies(
                        json -> {
                            assertThat(json)
                                    .extractingPath("$.content[0].productSlug")
                                    .isEqualTo("evo-runner");
                            assertThat(json)
                                    .extractingPath("$.content[0].name")
                                    .isEqualTo("Evo Runner");
                            assertThat(json)
                                    .extractingPath("$.content[0].line")
                                    .isEqualTo("PERFORMANCE");
                            assertThat(json).extractingPath("$.content[0].gender").isEqualTo("MEN");
                            assertThat(json)
                                    .extractingPath("$.content[0].imageUrl")
                                    .isEqualTo("https://cdn.example/EVO1/1.webp");
                            assertThat(json)
                                    .extractingPath("$.content[0].hoverImageUrl")
                                    .isEqualTo("https://cdn.example/EVO1/2.webp");
                            assertThat(json)
                                    .extractingPath("$.content[0].price.list.amount")
                                    .isEqualTo(3_500_000);
                            assertThat(json)
                                    .extractingPath("$.content[0].price.sale.amount")
                                    .isEqualTo(2_800_000);
                            assertThat(json)
                                    .extractingPath("$.content[0].price.discountPercent")
                                    .isEqualTo(20);
                            assertThat(json).extractingPath("$.content[0].colorCount").isEqualTo(1);
                            assertThat(json)
                                    .extractingPath("$.content[0].badges")
                                    .asArray()
                                    .containsExactly("BEST_SELLER", "NEW");
                            assertThat(json)
                                    .extractingPath("$.content[0].rating.average")
                                    .isEqualTo(4.5);
                            assertThat(json)
                                    .extractingPath("$.content[0].rating.count")
                                    .isEqualTo(12);
                            assertThat(json)
                                    .extractingPath("$.content[0].soldOut")
                                    .isEqualTo(false);
                        });
    }

    @Test
    void card_withoutStockOrSale_isSoldOutWithoutSalePrice() {
        assertThat(mvc.get().uri("/api/v1/products?color=white&gender=WOMEN"))
                .bodyJson()
                .satisfies(
                        json -> {
                            assertThat(json)
                                    .extractingPath("$.content[0].colorwayCode")
                                    .isEqualTo("LUX2");
                            assertThat(json).extractingPath("$.content[0].soldOut").isEqualTo(true);
                            assertThat(json).extractingPath("$.content[0].hoverImageUrl").isNull();
                            assertThat(json).extractingPath("$.content[0].price.sale").isNull();
                            assertThat(json)
                                    .extractingPath("$.content[0].price.discountPercent")
                                    .isNull();
                            assertThat(json).extractingPath("$.content[0].colorCount").isEqualTo(2);
                            assertThat(json)
                                    .extractingPath("$.content[0].badges")
                                    .asArray()
                                    .isEmpty();
                        });
    }

    // ---- helpers ----

    private ListAssert<String> codes(String url) {
        return assertThat(codeList(url));
    }

    private List<String> codeList(String url) {
        MvcTestResult result = mvc.get().uri(url).exchange();
        assertThat(result).hasStatusOk();
        try {
            return JsonPath.read(
                    result.getResponse().getContentAsString(), "$.content[*].colorwayCode");
        } catch (UnsupportedEncodingException e) {
            throw new IllegalStateException(e);
        }
    }

    private static List<String> split(String codes) {
        return codes.isBlank() ? List.of() : List.of(codes.split(","));
    }

    private static Product product(
            String name, ProductLine line, Gender gender, Category category, String sport) {
        Product product = Product.draft(name, line, gender, category.getId());
        product.setAttribute("sport", sport);
        return product;
    }

    /** A colorway with one image and one size; stock_item has no FK to sku, so it is saved now. */
    private Colorway colorway(
            Product product,
            String code,
            Set<String> colors,
            long list,
            Long sale,
            int sold,
            String size,
            int onHand) {
        Colorway colorway = product.addColorway(code, code, colors, Money.ofMinor(list, VND));
        if (sale != null) {
            colorway.changePrice(Money.ofMinor(list, VND), Money.ofMinor(sale, VND));
        }
        colorway.addImage("https://cdn.example/" + code + "/1.webp");
        Sku sku = colorway.addSku(new Size(size, Integer.parseInt(size) * 10));
        stock.save(StockItem.of(sku.getId(), onHand));
        soldByCode.put(code, sold);
        return colorway;
    }

    private void publishAndSave(Product product, int daysAgo) {
        product.publish(Instant.now(clock).minus(Duration.ofDays(daysAgo)));
        products.save(product);
        entityManager.flush();
        jdbc.sql("UPDATE catalog.product SET avg_rating = 4.5, review_count = 12 WHERE id = ?")
                .param(product.getId())
                .update();
    }

    private void writeSoldCounts() {
        soldByCode.forEach(
                (code, sold) ->
                        jdbc.sql("UPDATE catalog.colorway SET sold_count = ? WHERE code = ?")
                                .params(sold, code)
                                .update());
    }
}
