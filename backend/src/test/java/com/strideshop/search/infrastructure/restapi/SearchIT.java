package com.strideshop.search.infrastructure.restapi;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.UnsupportedEncodingException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Currency;
import java.util.List;
import java.util.Map;
import java.util.Set;

import jakarta.persistence.EntityManager;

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
import com.strideshop.catalog.domain.model.Category;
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
import com.strideshop.search.application.dto.FacetCountsView;
import com.strideshop.search.application.dto.FacetCountsView.FacetValue;
import com.strideshop.search.application.dto.ProductSearchCriteria;
import com.strideshop.search.application.dto.SearchTerms;
import com.strideshop.search.application.port.driving.RefreshSearchIndexUseCase;
import com.strideshop.search.infrastructure.adapter.FacetCountsJdbcAdapter;
import com.strideshop.support.IntegrationTest;

/**
 * SRCH-02 end to end (FR-SRCH-05/06, D-9, D-10, ADR-0017): text search with typos and without
 * accents, and facet counts, on a small Vietnamese-named catalog.
 *
 * <pre>
 * Nam › Giày › Chạy bộ   Aero Runner   PERFORMANCE MEN running
 *   AER1 black  size 42 in stock
 *   AER2 white  size 42 in stock, size 43 in stock
 * Nam › Giày             Mesa Classic  HERITAGE    MEN lifestyle
 *   MESA1 black size 42 in stock
 * Nữ › Giày              Lux Flat      SPORTSWEAR  WOMEN lifestyle
 *   LUX1 pink   size 38 in stock
 * Nam › Giày             Zeta Ghost    DRAFT: never listed, its words never suggested
 * </pre>
 */
@IntegrationTest
@Transactional
class SearchIT {

    private static final Currency VND = Currency.getInstance("VND");

    @Autowired MockMvcTester mvc;
    @Autowired CategoryPersistenceAdapter categories;
    @Autowired ProductPersistenceAdapter products;
    @Autowired StockItemPersistenceAdapter stock;
    @Autowired RefreshSearchIndexUseCase refresh;
    @Autowired JdbcClient jdbc;
    @Autowired Clock clock;
    @Autowired EntityManager entityManager;

    @BeforeEach
    void catalog() {
        Category men = categories.save(Category.root("Nam", 1));
        Category menShoes = categories.save(Category.childOf(men, "Giày", 1));
        Category running = categories.save(Category.childOf(menShoes, "Chạy bộ", 1));
        Category women = categories.save(Category.root("Nữ", 2));
        Category womenShoes = categories.save(Category.childOf(women, "Giày", 1));

        Product aero =
                product("Aero Runner", ProductLine.PERFORMANCE, Gender.MEN, running, "running");
        colorway(aero, "AER1", "black", 3_000_000, "42");
        colorway(aero, "AER2", "white", 3_100_000, "42", "43");
        publish(aero);

        Product mesa =
                product("Mesa Classic", ProductLine.HERITAGE, Gender.MEN, menShoes, "lifestyle");
        colorway(mesa, "MESA1", "black", 2_000_000, "42");
        publish(mesa);

        Product lux =
                product("Lux Flat", ProductLine.SPORTSWEAR, Gender.WOMEN, womenShoes, "lifestyle");
        colorway(lux, "LUX1", "pink", 1_000_000, "38");
        publish(lux);

        Product zeta = product("Zeta Ghost", ProductLine.OTHER, Gender.MEN, menShoes, "lifestyle");
        colorway(zeta, "ZET1", "black", 1_000_000, "42");
        products.save(zeta); // stays DRAFT
        entityManager.flush();
    }

    // ---- text search (FR-SRCH-05, D-10) ----

    @ParameterizedTest(name = "q={0} -> {1}")
    @CsvSource(
            delimiter = '|',
            value = {
                "aero runner         | AER1,AER2",
                "aero runer          | AER1,AER2", // one letter missing
                "AERO                | AER1,AER2",
                "giay chay bo        | AER1,AER2", // category and sport, no accents
                "Giày chạy bộ        | AER1,AER2",
                "giay                | AER1,AER2,MESA1,LUX1",
                "den                 | AER1,MESA1", // colour label "Đen"
                "giay nu             | LUX1",
                "mesa trang          | ''", // no white Mesa
                "zeta                | ''", // draft: its words are not in the dictionary
                "qqqqxx              | ''",
                "'!!!'               | ''", // no word at all
            })
    void q_findsByNameCategoryColourAndSport(String q, String expected) {
        refresh.refresh();

        assertThat(codes("/api/v1/products?q={q}", q))
                .containsExactlyInAnyOrderElementsOf(split(expected));
    }

    @Test
    void q_combinesWithFilters() {
        refresh.refresh();

        assertThat(codes("/api/v1/products?q={q}&color=white", "giay")).containsExactly("AER2");
        assertThat(codes("/api/v1/products?q={q}&category=nu", "giay")).containsExactly("LUX1");
    }

    // ---- facet counts (FR-SRCH-06, D-9) ----

    @Test
    void facets_withoutFilters_countEveryListedColorway() {
        refresh.refresh();

        FacetJson facets = facets("/api/v1/products/facets");

        assertThat(facets.of("gender")).containsExactly(Map.of("MEN", 3), Map.of("WOMEN", 1));
        assertThat(facets.of("color"))
                .containsExactly(Map.of("black", 2), Map.of("pink", 1), Map.of("white", 1));
        assertThat(facets.of("size"))
                .containsExactly(Map.of("42", 3), Map.of("38", 1), Map.of("43", 1));
        assertThat(facets.of("sport"))
                .containsExactly(Map.of("lifestyle", 2), Map.of("running", 2));
        assertThat(facets.of("line"))
                .containsExactlyInAnyOrder(
                        Map.of("HERITAGE", 1), Map.of("PERFORMANCE", 2), Map.of("SPORTSWEAR", 1));
    }

    /** Chọn đen: nhóm màu vẫn đếm màu khác (để đổi ý), các nhóm khác chỉ đếm hàng màu đen. */
    @Test
    void facets_ignoreTheirOwnFilter() {
        refresh.refresh();

        FacetJson facets = facets("/api/v1/products/facets?color=black");

        assertThat(facets.of("color"))
                .containsExactly(Map.of("black", 2), Map.of("pink", 1), Map.of("white", 1));
        assertThat(facets.of("gender")).containsExactly(Map.of("MEN", 2));
        assertThat(facets.of("size")).containsExactly(Map.of("42", 2));
    }

    /** Số trên một giá trị bằng số kết quả khi bấm vào nó. */
    @ParameterizedTest(name = "{0}")
    @CsvSource({
        "'', color, white",
        "'', size, 43",
        "color=black, gender, MEN",
        "q=giay&gender=MEN, color, black",
        "category=nam, sport, running",
    })
    void facetCount_equalsTheResultsOfClickingIt(String query, String facet, String value) {
        refresh.refresh();

        int count = facets("/api/v1/products/facets?" + query).count(facet, value);
        String clicked = "/api/v1/products?" + query + "&" + facet + "=" + value;

        assertThat(count).isPositive().isEqualTo(total(clicked));
    }

    @Test
    void facets_forATextQuery_countOnlyMatches_andANonMatchIsEmpty() {
        refresh.refresh();

        assertThat(facets("/api/v1/products/facets?q=mesa").of("color"))
                .containsExactly(Map.of("black", 1));
        assertThat(facets("/api/v1/products/facets?q=qqqqxx").of("color")).isEmpty();
    }

    // ---- refresh (ADR-0017) ----

    @Test
    void refresh_writesOnlyWhatChanged() {
        assertThat(refresh.refresh()).isEqualTo(5); // every colorway, the draft too (not listed)
        assertThat(refresh.refresh()).isZero();

        sql("UPDATE catalog.colorway SET list_price = 2100000 WHERE code = 'MESA1'");

        assertThat(refresh.refresh()).isEqualTo(1);
    }

    @Test
    void refresh_picksUpRenameHideSellOutAndDelete() {
        refresh.refresh();

        sql("UPDATE catalog.product SET name = 'Mesa Nova' WHERE name = 'Mesa Classic'");
        sql("UPDATE catalog.colorway SET hidden = true WHERE code = 'AER2'");
        sql(
                "UPDATE inventory.stock_item SET on_hand = 0 WHERE sku_id IN (SELECT k.id FROM"
                        + " catalog.sku k JOIN catalog.colorway c ON c.id = k.colorway_id"
                        + " WHERE c.code = 'LUX1')");
        sql("DELETE FROM catalog.colorway WHERE code = 'ZET1'");
        refresh.refresh();

        assertThat(codes("/api/v1/products?q={q}", "nova")).containsExactly("MESA1");
        assertThat(codes("/api/v1/products?q={q}", "classic")).isEmpty();
        assertThat(codes("/api/v1/products?q={q}", "runner")).containsExactly("AER1");
        FacetJson facets = facets("/api/v1/products/facets");
        assertThat(facets.of("color")).containsExactly(Map.of("black", 2), Map.of("pink", 1));
        assertThat(facets.of("size")).containsExactly(Map.of("42", 2));
        assertThat(jdbc.sql("SELECT count(*) FROM search.listing").query(Integer.class).single())
                .isEqualTo(4);
        assertThat(
                        jdbc.sql("SELECT count(*) FROM search.word WHERE word = 'classic'")
                                .query(Integer.class)
                                .single())
                .isZero();
    }

    /** Trang danh mục được nhớ: số đếm đổi sau khi hết hạn chứ không ngay. Có chữ thì không nhớ. */
    @Test
    void categoryPageCounts_areCached_textQueriesAreNot() {
        refresh.refresh();
        FacetCountsJdbcAdapter cached = new FacetCountsJdbcAdapter(jdbc, Duration.ofMinutes(1));
        ProductSearchCriteria all = criteria(null);
        ProductSearchCriteria mesa = criteria("mesa");
        SearchTerms mesaTerms = new SearchTerms(List.of(List.of("mesa")));
        FacetCountsView before = cached.count(all, SearchTerms.ANY);
        cached.count(mesa, mesaTerms);

        sql("UPDATE catalog.colorway SET hidden = true WHERE code = 'MESA1'");
        refresh.refresh();

        assertThat(cached.count(all, SearchTerms.ANY)).isEqualTo(before);
        assertThat(cached.count(mesa, mesaTerms).color()).isEmpty();
        assertThat(before.color()).contains(new FacetValue("black", 2));
    }

    // ---- suggestions while typing (FR-SRCH-07, SRCH-03) ----

    @ParameterizedTest(name = "q={0} -> {1}")
    @CsvSource(
            delimiter = '|',
            value = {
                "ae          | AER1", // one per product, its first colorway
                "AERO TRANG  | AER2", // the colorway that matches
                "giay ch     | AER1", // every word is a prefix: "giày chạy"
                "gi          | AER1,LUX1,MESA1", // same sales: by name
                "nu gi       | LUX1",
                "ze          | ''", // draft
                "'!!'        | ''",
                "a           | ''", // under 2 characters
            })
    void suggestions_matchEveryWordAsAPrefix(String q, String expected) {
        refresh.refresh();

        assertThat(suggested(q)).containsExactlyElementsOf(split(expected));
    }

    @Test
    void suggestions_putBestSellersFirst_andStopAtEight() {
        sql("UPDATE catalog.colorway SET sold_count = 50 WHERE code = 'MESA1'");
        Category bulk = categories.save(Category.root("Kho", 9));
        for (int i = 1; i <= 9; i++) {
            Product product =
                    product("Bulk " + i, ProductLine.OTHER, Gender.UNISEX, bulk, "training");
            colorway(product, "BLK" + i, "black", 500_000, "40");
            publish(product);
        }
        entityManager.flush();
        refresh.refresh();

        assertThat(suggested("gi")).first().isEqualTo("MESA1");
        assertThat(suggested("bulk")).hasSize(8);
    }

    @Test
    void suggestions_skipAColorwayHiddenSinceTheLastRefresh() {
        refresh.refresh();
        sql("UPDATE catalog.colorway SET hidden = true WHERE code IN ('AER1', 'AER2')");

        assertThat(suggested("aero")).isEmpty();
    }

    @Test
    void suggestion_carriesWhatTheBoxShows() {
        refresh.refresh();

        String json = body("/api/v1/search/suggestions?q={q}", "lux");

        assertThat(JsonPath.<String>read(json, "$.data[0].name")).isEqualTo("Lux Flat");
        assertThat(JsonPath.<String>read(json, "$.data[0].productSlug")).isEqualTo("lux-flat");
        assertThat(JsonPath.<String>read(json, "$.data[0].colorName")).isEqualTo("LUX1");
        assertThat(JsonPath.<String>read(json, "$.data[0].imageUrl"))
                .isEqualTo("https://cdn.example/LUX1/1.webp");
        assertThat(JsonPath.<Integer>read(json, "$.data[0].price.list.amount"))
                .isEqualTo(1_000_000);
    }

    // ---- helpers ----

    private List<String> suggested(String q) {
        return JsonPath.read(body("/api/v1/search/suggestions?q={q}", q), "$.data[*].colorwayCode");
    }

    private static ProductSearchCriteria criteria(String q) {
        return new ProductSearchCriteria(
                null, q, null, null, null, null, null, null, null, false, null, 0, 48);
    }

    private List<String> codes(String url, Object... vars) {
        return JsonPath.read(body(url, vars), "$.content[*].colorwayCode");
    }

    private int total(String url) {
        return JsonPath.read(body(url), "$.totalElements");
    }

    private FacetJson facets(String url) {
        return new FacetJson(body(url));
    }

    private String body(String url, Object... vars) {
        MvcTestResult result = mvc.get().uri(url, vars).exchange();
        assertThat(result).hasStatusOk();
        try {
            return result.getResponse().getContentAsString();
        } catch (UnsupportedEncodingException e) {
            throw new IllegalStateException(e);
        }
    }

    /** One facet group as {@code [{value: count}, …]} in the order the API returns. */
    private record FacetJson(String json) {

        List<Map<String, Integer>> of(String facet) {
            List<Map<String, Object>> values = JsonPath.read(json, "$.data." + facet);
            return values.stream()
                    .map(v -> Map.of((String) v.get("value"), (Integer) v.get("count")))
                    .toList();
        }

        int count(String facet, String value) {
            return of(facet).stream()
                    .filter(v -> v.containsKey(value))
                    .map(v -> v.get(value))
                    .findFirst()
                    .orElse(0);
        }
    }

    private void sql(String statement) {
        entityManager.flush();
        jdbc.sql(statement).update();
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

    private void colorway(Product product, String code, String color, long price, String... sizes) {
        var colorway = product.addColorway(code, code, Set.of(color), Money.ofMinor(price, VND));
        colorway.addImage("https://cdn.example/" + code + "/1.webp");
        for (String size : sizes) {
            Sku sku = colorway.addSku(new Size(size, Integer.parseInt(size) * 10));
            stock.save(StockItem.of(sku.getId(), 3));
        }
    }

    private void publish(Product product) {
        product.publish(Instant.now(clock).minus(Duration.ofDays(60)));
        products.save(product);
    }
}
