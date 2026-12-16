package com.strideshop.catalog.infrastructure.restapi;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

import com.jayway.jsonpath.JsonPath;
import com.strideshop.support.IntegrationTest;

/**
 * ADM-01 acceptance over HTTP on PostgreSQL (FR-ADM-01): an admin builds a product and the shop
 * shows it; hiding any part takes it out of the shop; two admins at once → one 409. Not
 * {@code @Transactional}: every request commits as in production; {@link #cleanUp()} deletes it.
 */
@IntegrationTest
class AdminCatalogIT {

    private static final String ADMIN = "/api/v1/admin";

    private static final String COLOR =
            """
            "colorName": "Ember Red", "colorFamilies": ["red"], "badges": ["TRENDING"],
            "listPrice": {"amount": 2000000, "currency": "VND"},
            "salePrice": {"amount": 1500000, "currency": "VND"}
            """;

    @Autowired MockMvcTester mvc;
    @Autowired JwtEncoder encoder;
    @Autowired JdbcClient jdbc;

    private String token;
    private String categoryId;

    @BeforeEach
    void adminAndCategory() {
        token = adminToken();
        String men =
                created(post("/categories", "{\"name\":\"Men\",\"sortOrder\":1}"), "$.data.id");
        categoryId =
                created(
                        post(
                                "/categories",
                                "{\"parentId\":\"%s\",\"name\":\"Shoes\",\"sortOrder\":1}"
                                        .formatted(men)),
                        "$.data.id");
    }

    @AfterEach
    void cleanUp() {
        jdbc.sql("DELETE FROM cart.cart").update();
        jdbc.sql("DELETE FROM inventory.stock_item").update();
        jdbc.sql("DELETE FROM catalog.product").update();
        jdbc.sql("DELETE FROM catalog.category WHERE parent_id IS NOT NULL").update();
        jdbc.sql("DELETE FROM catalog.category").update();
        jdbc.sql("DELETE FROM identity.account WHERE email LIKE '%-admin@example.com'").update();
    }

    @Nested
    class Building {

        @Test
        void productBuiltStepByStep_isInTheShopOncePublished() {
            String product = createProduct("Nova Dash");
            assertThat(shopCodes("")).isEmpty();
            String colorway = addColorway(product, "NOVA01");
            String sku = addSku(product, colorway, "40 2/3", 407);

            String stock =
                    jdbc.sql(
                                    "SELECT on_hand || '|' || reserved FROM inventory.stock_item"
                                            + " WHERE sku_id = CAST(? AS uuid)")
                            .param(sku)
                            .query(String.class)
                            .single();
            assertThat(stock).isEqualTo("0|0");
            // no image yet
            assertCode(publish(product), HttpStatus.CONFLICT, "PRODUCT_NOT_PUBLISHABLE");
            addImage(colorway);

            MvcTestResult published = publish(product);

            assertThat(published).hasStatusOk();
            assertJson(published, "$.data.status", "PUBLISHED");
            assertJson(published, "$.data.colorways[0].skus[0].code", "NOVA01-40_2_3");
            assertJson(published, "$.data.colorways[0].salePrice.amount", 1_500_000);
            assertThat((Object) read(published, "$.data.releasedAt")).isNotNull();
            assertThat(shopCodes("")).containsExactly("NOVA01");
        }

        @Test
        void namesAndCodesAlreadyTaken_are409() {
            String product = createProduct("Nova Dash");
            addColorway(product, "NOVA01");
            String other = createProduct("Echo Dash");

            assertCode(
                    post("/products", productBody("Nova  Dash", null)),
                    HttpStatus.CONFLICT,
                    "PRODUCT_SLUG_TAKEN");
            assertCode(
                    post("/products/" + product + "/colorways", colorwayBody(product, "NOVA01")),
                    HttpStatus.CONFLICT,
                    "DUPLICATE_COLORWAY");
            assertCode(
                    post("/products/" + other + "/colorways", colorwayBody(other, "NOVA01")),
                    HttpStatus.CONFLICT,
                    "DUPLICATE_COLORWAY");
            assertCode(
                    post("/categories", "{\"name\":\"men\",\"sortOrder\":2}"),
                    HttpStatus.CONFLICT,
                    "CATEGORY_SLUG_TAKEN");
        }

        @Test
        void refusedSize_leavesNoStockRow_andTheSameVersion() {
            String product = createProduct("Nova Dash");
            String colorway = addColorway(product, "NOVA01");
            addSku(product, colorway, "42", 420);
            long before = version(product);

            assertCode(
                    post("/colorways/" + colorway + "/skus", skuBody(before, "42", 420)),
                    HttpStatus.CONFLICT,
                    "DUPLICATE_SIZE");

            assertThat(version(product)).isEqualTo(before);
            assertThat(
                            jdbc.sql("SELECT count(*) FROM inventory.stock_item")
                                    .query(Integer.class)
                                    .single())
                    .isOne();
        }

        @ParameterizedTest
        @ValueSource(
                strings = {
                    "{\"amount\":0,\"currency\":\"VND\"}",
                    "{\"amount\":2000000,\"currency\":\"USD\"}",
                    "{\"amount\":2000000000,\"currency\":\"VND\"}"
                })
        void badPrices_are400(String price) {
            String product = createProduct("Nova Dash");
            String body =
                    "{\"version\":0,\"code\":\"NOVA01\",\"colorName\":\"Red\","
                            + "\"colorFamilies\":[\"red\"],\"listPrice\":"
                            + price
                            + "}";

            assertCode(
                    post("/products/" + product + "/colorways", body),
                    HttpStatus.BAD_REQUEST,
                    "VALIDATION_FAILED");
        }

        @Test
        void salePriceNotBelowListPrice_is400() {
            String product = createProduct("Nova Dash");
            String body = colorwayBody(product, "NOVA01").replace("1500000", "2000000");

            assertThat(post("/products/" + product + "/colorways", body))
                    .hasStatus(HttpStatus.BAD_REQUEST);
        }

        @Test
        void unknownIds_are404() {
            String nobody = UUID.randomUUID().toString();
            String product = createProduct("Nova Dash");

            assertNotFound(
                    post("/products", productBody("Echo", null).replace(categoryId, nobody)),
                    "CATEGORY_NOT_FOUND");
            assertNotFound(
                    put("/products/" + product, productBody("X", 0L).replace(categoryId, nobody)),
                    "CATEGORY_NOT_FOUND");
            assertNotFound(
                    post(
                            "/categories",
                            "{\"parentId\":\"%s\",\"name\":\"X\",\"sortOrder\":1}"
                                    .formatted(nobody)),
                    "CATEGORY_NOT_FOUND");
            assertNotFound(
                    put("/categories/" + nobody, categoryBody(0, "X", false)),
                    "CATEGORY_NOT_FOUND");
            assertNotFound(get("/products/" + nobody), "PRODUCT_NOT_FOUND");
            assertNotFound(get("/products/" + nobody + "/last-edit"), "PRODUCT_NOT_FOUND");
            assertNotFound(get("/products/" + nobody + "/stock"), "PRODUCT_NOT_FOUND");
            assertNotFound(
                    post("/products/" + nobody + "/publish", "{\"version\":0}"),
                    "PRODUCT_NOT_FOUND");
            assertNotFound(
                    put("/colorways/" + nobody, editColorwayBody(0, false)), "COLORWAY_NOT_FOUND");
            assertNotFound(
                    post("/colorways/" + nobody + "/skus", skuBody(0, "42", 420)),
                    "COLORWAY_NOT_FOUND");
            assertNotFound(
                    put("/skus/" + nobody, "{\"version\":0,\"hidden\":true}"), "SKU_NOT_FOUND");
        }

        private void assertNotFound(MvcTestResult result, String code) {
            assertCode(result, HttpStatus.NOT_FOUND, code);
        }
    }

    @Nested
    class Hiding {

        @Test
        void archivedProduct_leavesTheShop_andComesBackWithItsReleaseDate() {
            String product = onSale("Nova Dash", "NOVA01");
            String released = read(get("/products/" + product), "$.data.releasedAt");

            assertThat(
                            post(
                                    "/products/" + product + "/archive",
                                    "{\"version\":" + version(product) + "}"))
                    .hasStatusOk();
            assertThat(shopCodes("")).isEmpty();
            assertThat(shopPage("NOVA01")).hasStatus(HttpStatus.NOT_FOUND);

            MvcTestResult again = publish(product);
            assertThat(again).hasStatusOk();
            assertJson(again, "$.data.releasedAt", released);
            assertThat(shopCodes("")).containsExactly("NOVA01");
        }

        @Test
        void hiddenColorway_isNowhereInTheShop() {
            String product = onSale("Nova Dash", "NOVA01");
            String second = addColorway(product, "NOVA02"); // added while on sale: hidden
            assertCode(
                    put("/colorways/" + second, editColorwayBody(version(product), false)),
                    HttpStatus.CONFLICT,
                    "COLORWAY_NOT_READY");
            String sku = addSku(product, second, "42", 420);
            addImage(second);
            stock(sku);

            assertThat(shopCodes("")).containsExactly("NOVA01");
            assertThat(shopPage("NOVA02")).hasStatus(HttpStatus.NOT_FOUND);
            assertThat(body(shopPage("NOVA01"))).doesNotContain("NOVA02");
            assertThat(addToCart(sku)).hasStatus(HttpStatus.NOT_FOUND);

            assertThat(put("/colorways/" + second, editColorwayBody(version(product), false)))
                    .hasStatusOk();

            assertThat(shopCodes("")).containsExactlyInAnyOrder("NOVA01", "NOVA02");
            assertThat(body(shopPage("NOVA01"))).contains("NOVA02");
            assertThat(addToCart(sku)).hasStatus2xxSuccessful();
        }

        @Test
        void hiddenSize_cannotBeSeenFilteredOrBought() {
            String product = onSale("Nova Dash", "NOVA01");
            String sku = read(get("/products/" + product), "$.data.colorways[0].skus[0].id");
            stock(sku);
            assertThat(shopCodes("&size=42")).containsExactly("NOVA01");
            assertThat(body(shopPage("NOVA01"))).contains(sku);

            assertThat(
                            put(
                                    "/skus/" + sku,
                                    "{\"version\":%d,\"hidden\":true}".formatted(version(product))))
                    .hasStatusOk();

            assertThat(body(shopPage("NOVA01"))).doesNotContain(sku);
            assertThat(shopCodes("&size=42")).isEmpty();
            assertThat(addToCart(sku)).hasStatus(HttpStatus.NOT_FOUND);
        }

        @Test
        void stock_listsEverySku_hiddenOnesToo_andWhatCustomersHold() {
            String product = createProduct("Nova Dash");
            String colorway = addColorway(product, "NOVA01");
            String small = addSku(product, colorway, "41", 410);
            String large = addSku(product, colorway, "42", 420);
            stock(small);
            jdbc.sql("UPDATE inventory.stock_item SET reserved = 2 WHERE sku_id = CAST(? AS uuid)")
                    .param(small)
                    .update();
            assertThat(
                            put(
                                    "/skus/" + large,
                                    "{\"version\":" + version(product) + ",\"hidden\":true}"))
                    .hasStatusOk();

            MvcTestResult result = get("/products/" + product + "/stock");

            assertThat(result).hasStatusOk();
            List<Object> bySku = read(result, "$.data[?(@.skuId == '" + small + "')]");
            assertThat(bySku)
                    .containsExactly(
                            Map.of("skuId", small, "onHand", 5, "reserved", 2, "available", 3));
            List<Integer> hidden = read(result, "$.data[?(@.skuId == '" + large + "')].onHand");
            assertThat(hidden).containsExactly(0);
            String other = createProduct("Terra Walk");
            List<Object> none = read(get("/products/" + other + "/stock"), "$.data");
            assertThat(none).isEmpty();
        }

        @Test
        void hiddenCategory_leavesTheMenuWithItsChildren_butAdminStillSeesIt() {
            String men = read(get("/categories"), "$.data[0].id");

            assertThat(put("/categories/" + men, categoryBody(0, "Men", true))).hasStatusOk();

            List<Object> menu = read(shop("/api/v1/categories/tree"), "$.data");
            assertThat(menu).isEmpty();
            List<Boolean> hidden = read(get("/categories"), "$.data[*].hidden");
            assertThat(hidden).containsExactly(true, false);
        }
    }

    @Nested
    class EditingTogether {

        /** The second admin still has the page from before the first one saved. */
        @Test
        void staleVersion_is409_evenWhenTheOtherAdminChangedOnlyAColorway() {
            String product = createProduct("Nova Dash");
            String colorway = addColorway(product, "NOVA01");
            long seenByBoth = version(product);

            assertThat(put("/colorways/" + colorway, editColorwayBody(seenByBoth, false)))
                    .hasStatusOk();

            assertCode(
                    put("/products/" + product, productBody("Nova Dash 2", seenByBoth)),
                    HttpStatus.CONFLICT,
                    "CONCURRENT_MODIFICATION");
            assertJson(get("/products/" + product), "$.data.name", "Nova Dash");

            MvcTestResult retry =
                    put("/products/" + product, productBody("Nova Dash 2", version(product)));
            assertThat(retry).hasStatusOk();
            assertJson(retry, "$.data.name", "Nova Dash 2");
            assertJson(retry, "$.data.slug", "nova-dash");
        }

        /** What the refused admin is told (WEB-15): a colleague's email, not an id. */
        @Test
        void lastEdit_namesTheAdminWhoSavedLast_notTheOneRefused() {
            String product = createProduct("Nova Dash");
            assertThat((Object) read(get("/products/" + product + "/last-edit"), "$.data.email"))
                    .isNull();
            String an = registered("an-admin@example.com");
            String binh = registered("binh-admin@example.com");

            token = tokenOf(an);
            String colorway = addColorway(product, "NOVA01");
            long seenByBoth = version(product);
            assertThat(put("/colorways/" + colorway, editColorwayBody(seenByBoth, false)))
                    .hasStatusOk();
            token = tokenOf(binh);
            assertCode(
                    put("/products/" + product, productBody("Nova Dash 2", seenByBoth)),
                    HttpStatus.CONFLICT,
                    "CONCURRENT_MODIFICATION");

            MvcTestResult lastEdit = get("/products/" + product + "/last-edit");
            assertJson(lastEdit, "$.data.email", "an-admin@example.com");
            assertThat((Object) read(lastEdit, "$.data.at")).isNotNull();
        }

        /** Saving writes every mapped column: the editor must survive the flush after the claim. */
        @Test
        void editThatChangesNothing_stillCountsAsAnEdit() {
            String product = createProduct("Nova Dash");
            token = tokenOf(registered("an-admin@example.com"));

            assertThat(put("/products/" + product, productBody("Nova Dash", 0L))).hasStatusOk();

            assertJson(
                    get("/products/" + product + "/last-edit"),
                    "$.data.email",
                    "an-admin@example.com");
        }

        private String registered(String email) {
            assertThat(
                            mvc.post()
                                    .uri("/api/v1/auth/register")
                                    .contentType(MediaType.APPLICATION_JSON)
                                    .content(
                                            "{\"email\":\"%s\",\"password\":\"long-enough-pass-9\"}"
                                                    .formatted(email))
                                    .exchange())
                    .hasStatus(HttpStatus.CREATED);
            return jdbc.sql("SELECT CAST(id AS text) FROM identity.account WHERE email = ?")
                    .param(email)
                    .query(String.class)
                    .single();
        }

        @Test
        void versionInTheAnswer_isGoodForTheNextEdit() {
            String product = createProduct("Nova Dash");

            Number next =
                    read(put("/products/" + product, productBody("Nova 2", 0L)), "$.data.version");

            assertThat(put("/products/" + product, productBody("Nova 3", next.longValue())))
                    .hasStatusOk();
        }

        @Test
        void staleCategory_is409() {
            assertThat(put("/categories/" + categoryId, categoryBody(0, "Footwear", false)))
                    .hasStatusOk();

            assertCode(
                    put("/categories/" + categoryId, categoryBody(0, "Trainers", false)),
                    HttpStatus.CONFLICT,
                    "CONCURRENT_MODIFICATION");
        }

        /** Exactly one wins, the rest get a clean 409. */
        @Test
        void manyAdminsAtTheSameMoment_oneWins() throws Exception {
            String product = createProduct("Nova Dash");
            int admins = 20;
            CountDownLatch start = new CountDownLatch(1);
            List<Future<Integer>> answers = new ArrayList<>();
            try (ExecutorService pool = Executors.newFixedThreadPool(admins)) {
                for (int i = 0; i < admins; i++) {
                    String body = productBody("Nova " + i, 0L);
                    answers.add(
                            pool.submit(
                                    () -> {
                                        start.await();
                                        return put("/products/" + product, body)
                                                .getResponse()
                                                .getStatus();
                                    }));
                }
                start.countDown();
            }
            List<Integer> statuses = new ArrayList<>();
            for (Future<Integer> answer : answers) {
                statuses.add(answer.get());
            }

            assertThat(statuses).filteredOn(s -> s == 200).hasSize(1);
            assertThat(statuses).filteredOn(s -> s == 409).hasSize(admins - 1);
        }
    }

    @Nested
    class Listing {

        @Test
        void list_filtersByStatusNameAndCode_lastEditedFirst() {
            String nova = onSale("Nova Dash", "NOVA01");
            createProduct("Echo 100% Trail");
            String colorway = read(get("/products/" + nova), "$.data.colorways[0].id");
            assertThat(put("/colorways/" + colorway, editColorwayBody(version(nova), false)))
                    .hasStatusOk();

            assertThat(names("")).containsExactly("Nova Dash", "Echo 100% Trail");
            assertThat(names("?status=DRAFT")).containsExactly("Echo 100% Trail");
            assertThat(names("?q=dAsH")).containsExactly("Nova Dash");
            assertThat(names("?q=nova0")).containsExactly("Nova Dash");
            assertThat(names("?q=0%25")).containsExactly("Echo 100% Trail");
            assertThat(names("?q=_")).isEmpty();
            assertThat(names("?page=2&pageSize=1")).containsExactly("Echo 100% Trail");
            assertThat(names("?page=9")).isEmpty();
        }

        private List<String> names(String query) {
            return read(get("/products" + query), "$.content[*].name");
        }
    }

    // ---- what an admin does

    private String createProduct(String name) {
        return created(post("/products", productBody(name, null)), "$.data.id");
    }

    private String addColorway(String product, String code) {
        List<String> ids =
                created(
                        post("/products/" + product + "/colorways", colorwayBody(product, code)),
                        "$.data.colorways[?(@.code == '" + code + "')].id");
        return ids.getFirst();
    }

    private String addSku(String product, String colorway, String size, int order) {
        List<String> ids =
                created(
                        post(
                                "/colorways/" + colorway + "/skus",
                                skuBody(version(product), size, order)),
                        "$.data.colorways[?(@.id == '" + colorway + "')].skus[-1:].id");
        return ids.getFirst();
    }

    private MvcTestResult publish(String product) {
        return post("/products/" + product + "/publish", "{\"version\":" + version(product) + "}");
    }

    private String onSale(String name, String code) {
        String product = createProduct(name);
        String colorway = addColorway(product, code);
        addSku(product, colorway, "42", 420);
        addImage(colorway);
        assertThat(publish(product)).hasStatusOk();
        return product;
    }

    /** Images get their API in ADM-02. */
    private void addImage(String colorway) {
        jdbc.sql(
                        "INSERT INTO catalog.colorway_image (colorway_id, position, url)"
                                + " VALUES (CAST(? AS uuid), 0, 'https://cdn.example/1.webp')")
                .param(colorway)
                .update();
    }

    /** Receiving goods gets its API in ADM-03. */
    private void stock(String sku) {
        jdbc.sql("UPDATE inventory.stock_item SET on_hand = 5 WHERE sku_id = CAST(? AS uuid)")
                .param(sku)
                .update();
    }

    private long version(String product) {
        Number version = read(get("/products/" + product), "$.data.version");
        return version.longValue();
    }

    // ---- bodies

    private String productBody(String name, Long version) {
        return """
        {%s"name": "%s", "line": "PERFORMANCE", "gender": "MEN", "categoryId": "%s",
         "attributes": {"sport": "running"}, "promotionExcluded": false}
        """
                .formatted(
                        version == null ? "" : "\"version\": " + version + ", ", name, categoryId);
    }

    private String colorwayBody(String product, String code) {
        return "{\"version\": " + version(product) + ", \"code\": \"" + code + "\", " + COLOR + "}";
    }

    private static String editColorwayBody(long version, boolean hidden) {
        return "{\"version\": " + version + ", \"hidden\": " + hidden + ", " + COLOR + "}";
    }

    private static String skuBody(long version, String size, int order) {
        return "{\"version\":%d,\"sizeLabel\":\"%s\",\"sizeOrder\":%d}"
                .formatted(version, size, order);
    }

    private static String categoryBody(long version, String name, boolean hidden) {
        return "{\"version\":%d,\"name\":\"%s\",\"sortOrder\":1,\"hidden\":%s}"
                .formatted(version, name, hidden);
    }

    // ---- HTTP

    private MvcTestResult get(String path) {
        return call(HttpMethod.GET, path, "");
    }

    private MvcTestResult post(String path, String body) {
        return call(HttpMethod.POST, path, body);
    }

    private MvcTestResult put(String path, String body) {
        return call(HttpMethod.PUT, path, body);
    }

    private MvcTestResult call(HttpMethod method, String path, String body) {
        return mvc.method(method)
                .uri(URI.create(ADMIN + path))
                .header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(body)
                .exchange();
    }

    private MvcTestResult shop(String url) {
        return mvc.get().uri(url).exchange();
    }

    private MvcTestResult shopPage(String code) {
        return shop("/api/v1/products/" + code);
    }

    private List<String> shopCodes(String query) {
        return read(shop("/api/v1/products?pageSize=50" + query), "$.content[*].colorwayCode");
    }

    private MvcTestResult addToCart(String sku) {
        return mvc.post()
                .uri("/api/v1/cart/items")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"skuId\":\"" + sku + "\",\"quantity\":1}")
                .exchange();
    }

    private static <T> T created(MvcTestResult result, String path) {
        assertThat(result).hasStatus(HttpStatus.CREATED);
        return read(result, path);
    }

    private static String body(MvcTestResult result) {
        return new String(result.getResponse().getContentAsByteArray(), StandardCharsets.UTF_8);
    }

    private static <T> T read(MvcTestResult result, String path) {
        return JsonPath.read(body(result), path);
    }

    private static void assertJson(MvcTestResult result, String path, Object expected) {
        assertThat((Object) read(result, path)).isEqualTo(expected);
    }

    private static void assertCode(MvcTestResult result, HttpStatus status, String code) {
        assertThat(result).hasStatus(status);
        assertJson(result, "$.code", code);
    }

    private String adminToken() {
        return tokenOf(UUID.randomUUID().toString());
    }

    private String tokenOf(String accountId) {
        Instant now = Instant.now();
        return encoder.encode(
                        JwtEncoderParameters.from(
                                JwtClaimsSet.builder()
                                        .issuer("strideshop")
                                        .subject(accountId)
                                        .claim("roles", List.of("ADMIN"))
                                        .issuedAt(now)
                                        .expiresAt(now.plusSeconds(900))
                                        .build()))
                .getTokenValue();
    }
}
