package com.strideshop.ordering.infrastructure.restapi;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Currency;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import jakarta.servlet.http.Cookie;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

import com.jayway.jsonpath.JsonPath;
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
import com.strideshop.support.AsyncTasks;
import com.strideshop.support.IntegrationTest;
import com.strideshop.support.QuotedTerms;

/**
 * ORD-08 through HTTP on PostgreSQL, with real access tokens: whose order is it, who may see it.
 */
@IntegrationTest
class CustomerOrdersIT {

    private static final Currency VND = Currency.getInstance("VND");
    private static final String ORDERS = "/api/v1/orders";
    private static final String CHECKOUT_ORDERS = "/api/v1/checkout/orders";
    private static final String NOT_FOUND = "ORDER_NOT_FOUND";

    @Autowired MockMvcTester mvc;
    @Autowired JwtEncoder encoder;
    @Autowired CategoryPersistenceAdapter categories;
    @Autowired ProductPersistenceAdapter products;
    @Autowired StockItemPersistenceAdapter stockItems;
    @Autowired JdbcClient jdbc;
    @Autowired AsyncTasks asyncTasks;

    /** Account ids; {@link #token} turns one into an access token. */
    private final String lan = UUID.randomUUID().toString();

    private final String binh = UUID.randomUUID().toString();

    private UUID size42;
    private UUID size43;

    @BeforeEach
    void catalog() {
        Category shoes = categories.save(Category.root("Shoes", 1));
        Product evo =
                Product.draft("Evo Runner", ProductLine.PERFORMANCE, Gender.MEN, shoes.getId());
        Colorway black =
                evo.addColorway(
                        "EVO1", "Midnight Black", Set.of("black"), Money.ofMinor(900_000, VND));
        black.addImage("https://cdn.example/EVO1/1.webp");
        size42 = black.addSku(new Size("42", 420)).getId();
        size43 = black.addSku(new Size("43", 430)).getId();
        evo.publish(Instant.parse("2026-01-01T00:00:00Z"));
        products.save(evo);
        stockItems.save(StockItem.of(size42, 100));
        stockItems.save(StockItem.of(size43, 100));
    }

    @AfterEach
    void cleanUp() {
        asyncTasks.awaitIdle();
        for (String table :
                new String[] {
                    "common.idempotency_key",
                    "payment.payment",
                    "ordering.orders",
                    "inventory.reservation",
                    "inventory.inventory_movement",
                    "inventory.stock_item",
                    "cart.cart",
                    "catalog.product",
                    "catalog.category"
                }) {
            jdbc.sql("DELETE FROM " + table).update();
        }
    }

    @Test
    void customer_paysNoShipping_inTheQuoteAndInTheOrder_theGuestStillDoes() {
        add(lan, null, size42, 1);
        Cookie guestCart = add(null, null, size42, 1).getResponse().getCookie("cart_id");

        assertThat(shippingFee(quote(lan, null))).isZero();
        assertThat(shippingFee(quote(null, guestCart))).isEqualTo(30_000);

        String mine = number(place(lan, null, "COD"));
        MvcTestResult theirs = place(null, guestCart, "COD");
        assertThat(total(get(lan, ORDERS + "/" + mine, null))).isEqualTo(900_000);
        assertThat(
                        total(
                                get(
                                        null,
                                        CHECKOUT_ORDERS + "/" + number(theirs),
                                        theirs.getResponse().getCookie("order_access"))))
                .isEqualTo(930_000);
    }

    @Test
    void myOrders_areListedNewestFirst_inPages() {
        add(lan, null, size42, 2);
        add(lan, null, size43, 1);
        String oldest = number(place(lan, null, "COD"));
        String middle = buy(lan);
        String newest = buy(lan);
        buy(binh);
        placedAt(oldest, "2026-12-01T00:00:00Z");
        placedAt(middle, "2026-12-02T00:00:00Z");
        placedAt(newest, "2026-12-03T00:00:00Z");

        MvcTestResult first = get(lan, ORDERS + "?pageSize=2", null);
        MvcTestResult second = get(lan, ORDERS + "?page=2&pageSize=2", null);
        MvcTestResult beyond = get(lan, ORDERS + "?page=9&pageSize=2", null);

        assertThat(first).hasStatusOk();
        assertThat(first.getResponse().getHeader(HttpHeaders.CACHE_CONTROL)).isEqualTo("no-store");
        var json = assertThat(first).bodyJson();
        json.extractingPath("$.content[*].orderNumber").asArray().containsExactly(newest, middle);
        json.extractingPath("$.number").isEqualTo(1);
        json.extractingPath("$.totalElements").isEqualTo(3);
        json.extractingPath("$.totalPages").isEqualTo(2);
        var last = assertThat(second).bodyJson();
        last.extractingPath("$.content[*].orderNumber").asArray().containsExactly(oldest);
        last.extractingPath("$.content[0].status").isEqualTo("CONFIRMED_COD");
        last.extractingPath("$.content[0].paymentMethod").isEqualTo("COD");
        last.extractingPath("$.content[0].placedAt").isEqualTo("2026-12-01T00:00:00Z");
        last.extractingPath("$.content[0].total.amount").isEqualTo(2_700_000);
        last.extractingPath("$.content[0].productName").isEqualTo("Evo Runner");
        last.extractingPath("$.content[0].imageUrl").isEqualTo("https://cdn.example/EVO1/1.webp");
        last.extractingPath("$.content[0].totalQuantity").isEqualTo(3);
        assertThat(beyond).hasStatusOk();
        assertThat(beyond).bodyJson().extractingPath("$.content").asArray().isEmpty();
    }

    @Test
    void ordersPlacedAtTheSameInstant_neverRepeatAcrossPages() {
        List<String> placed = List.of(buy(lan), buy(lan), buy(lan), buy(lan));
        placed.forEach(number -> placedAt(number, "2026-12-01T00:00:00Z"));

        List<String> seen =
                List.of(1, 2, 3, 4).stream()
                        .map(page -> get(lan, ORDERS + "?pageSize=1&page=" + page, null))
                        .map(page -> (String) read(page, "$.content[0].orderNumber"))
                        .toList();

        assertThat(seen).containsExactlyInAnyOrderElementsOf(placed);
    }

    @Test
    void noOrdersYet_isAnEmptyPage() {
        assertThat(get(lan, ORDERS, null))
                .hasStatusOk()
                .bodyJson()
                .extractingPath("$.totalElements")
                .isEqualTo(0);
    }

    @Test
    void somebodyElsesOrder_looksExactlyLikeNoOrder() {
        String mine = buy(lan);

        MvcTestResult opened = get(lan, ORDERS + "/" + mine, null);
        MvcTestResult byBinh = get(binh, ORDERS + "/" + mine, null);
        MvcTestResult missing = get(binh, ORDERS + "/SS-2020-999999", null);

        assertThat(opened).hasStatusOk();
        assertThat(opened)
                .bodyJson()
                .extractingPath("$.data.statusHistory[*].status")
                .asArray()
                .containsExactly("PENDING_PAYMENT", "CONFIRMED_COD");
        assertThat(byBinh).hasStatus(HttpStatus.NOT_FOUND);
        assertThat((String) read(byBinh, "$.code")).isEqualTo(NOT_FOUND);
        assertThat((String) read(missing, "$.code")).isEqualTo(NOT_FOUND);
        assertThat((String) read(byBinh, "$.title")).isEqualTo(read(missing, "$.title"));
        assertThat(get(binh, ORDERS, null))
                .bodyJson()
                .extractingPath("$.content")
                .asArray()
                .isEmpty();
    }

    /** On a shared computer nothing is left behind that opens the order after signing out. */
    @Test
    void customersOrder_getsNoCookie_andTheCheckoutPagesFollowTheAccount() {
        add(lan, null, size42, 1);
        MvcTestResult placed = place(lan, null, "CARD");
        String number = number(placed);
        String page = CHECKOUT_ORDERS + "/" + number;

        assertThat(placed.getResponse().getCookie("order_access")).isNull();
        assertThat(get(lan, page, null)).hasStatusOk();
        assertThat(get(null, page, null)).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(get(binh, page, null)).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(pay(binh, number)).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(pay(null, number)).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(pay(lan, number)).hasStatusOk();
    }

    /** BD-15: same e-mail or not, an order placed as a guest stays a guest order. */
    @Test
    void guestOrder_isNotAdopted_byTheAccountSignedInLater() {
        Cookie cart = add(null, null, size42, 1).getResponse().getCookie("cart_id");
        MvcTestResult placed = place(null, cart, "COD");
        Cookie access = placed.getResponse().getCookie("order_access");

        assertThat(get(lan, ORDERS, null))
                .bodyJson()
                .extractingPath("$.totalElements")
                .isEqualTo(0);
        assertThat(get(lan, ORDERS + "/" + number(placed), access)).hasStatus(HttpStatus.NOT_FOUND);
        // the confirmation page of the browser that placed it keeps working after signing in
        assertThat(get(lan, CHECKOUT_ORDERS + "/" + number(placed), access)).hasStatusOk();
    }

    // ---- helpers ----

    private String buy(String account) {
        asyncTasks.awaitIdle(); // the previous order empties the cart after its response
        add(account, null, size42, 1);
        return number(place(account, null, "COD"));
    }

    private MvcTestResult add(String account, Cookie cookie, UUID skuId, int quantity) {
        MvcTestResult added =
                send(
                        mvc.post()
                                .uri("/api/v1/cart/items")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(
                                        "{\"skuId\":\""
                                                + skuId
                                                + "\",\"quantity\":"
                                                + quantity
                                                + "}"),
                        account,
                        cookie);
        assertThat(added).hasStatusOk();
        return added;
    }

    private MvcTestResult quote(String account, Cookie cookie) {
        return send(
                mvc.post()
                        .uri("/api/v1/checkout/quote")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"shippingMethod\":\"STANDARD\"}"),
                account,
                cookie);
    }

    private MvcTestResult place(String account, Cookie cookie, String paymentMethod) {
        MvcTestResult placed =
                send(
                        mvc.post()
                                .uri(CHECKOUT_ORDERS)
                                .header("Idempotency-Key", UUID.randomUUID().toString())
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(
                                        """
                                        {"email": "lan@example.com",
                                         "shippingAddress": {"fullName": "Tran Thi Lan",
                                                             "phone": "0900000000",
                                                             "line1": "1 Duong ABC",
                                                             "ward": "Phuong 1", "province": "Ha Noi"},
                                         "shippingMethod": "STANDARD", "paymentMethod": "%s",
                                         %s}
                                        """
                                                .formatted(
                                                        paymentMethod,
                                                        QuotedTerms.of(quote(account, cookie)))),
                        account,
                        cookie);
        assertThat(placed).hasStatus(HttpStatus.CREATED);
        return placed;
    }

    private MvcTestResult pay(String account, String orderNumber) {
        return send(
                mvc.post().uri(CHECKOUT_ORDERS + "/" + orderNumber + "/payment"), account, null);
    }

    private MvcTestResult get(String account, String url, Cookie cookie) {
        return send(mvc.get().uri(url), account, cookie);
    }

    private MvcTestResult send(
            MockMvcTester.MockMvcRequestBuilder request, String account, Cookie cookie) {
        if (account != null) {
            request.header("Authorization", "Bearer " + token(account));
        }
        if (cookie != null) {
            request.cookie(cookie);
        }
        return request.exchange();
    }

    private String token(String accountId) {
        Instant now = Instant.now();
        return encoder.encode(
                        JwtEncoderParameters.from(
                                JwtClaimsSet.builder()
                                        .issuer("strideshop")
                                        .subject(accountId)
                                        .claim("roles", List.of("CUSTOMER"))
                                        .issuedAt(now)
                                        .expiresAt(now.plusSeconds(900))
                                        .build()))
                .getTokenValue();
    }

    private void placedAt(String orderNumber, String instant) {
        jdbc.sql("UPDATE ordering.orders SET placed_at = ?::timestamptz WHERE order_number = ?")
                .param(instant)
                .param(orderNumber)
                .update();
    }

    private static String number(MvcTestResult placed) {
        return read(placed, "$.data.orderNumber");
    }

    private static int shippingFee(MvcTestResult quote) {
        return read(quote, "$.data.shippingFee.amount");
    }

    private static int total(MvcTestResult order) {
        return read(order, "$.data.total.amount");
    }

    private static <T> T read(MvcTestResult result, String path) {
        return JsonPath.read(
                new String(result.getResponse().getContentAsByteArray(), StandardCharsets.UTF_8),
                path);
    }
}
