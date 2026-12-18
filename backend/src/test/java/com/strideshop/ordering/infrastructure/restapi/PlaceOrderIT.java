package com.strideshop.ordering.infrastructure.restapi;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Currency;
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
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;
import org.springframework.transaction.support.TransactionTemplate;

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
import com.strideshop.ordering.application.port.driving.MarkOrderPaidUseCase;
import com.strideshop.support.AsyncTasks;
import com.strideshop.support.IntegrationTest;
import com.strideshop.support.QuotedTerms;

/**
 * ORD-03, ORD-05 end to end on PostgreSQL, through HTTP: cart → {@code POST /checkout/orders}. Not
 * {@code @Transactional}: a failed checkout must really roll back, so every test commits and {@link
 * #cleanUp()} deletes what it wrote.
 */
@IntegrationTest
class PlaceOrderIT {

    private static final Currency VND = Currency.getInstance("VND");
    private static final String ORDER =
            """
            {"email": "guest@example.com",
             "shippingAddress": {"fullName": "Nguyen Van A", "phone": "0900000000",
                                 "line1": "1 Duong ABC", "ward": "Phuong 1", "province": "Ha Noi"},
             "shippingMethod": "STANDARD", "paymentMethod": "%s",
             %s}
            """;

    @Autowired MockMvcTester mvc;
    @Autowired CategoryPersistenceAdapter categories;
    @Autowired ProductPersistenceAdapter products;
    @Autowired StockItemPersistenceAdapter stockItems;
    @Autowired JdbcClient jdbc;
    @Autowired AsyncTasks asyncTasks;
    @Autowired MarkOrderPaidUseCase markOrderPaid;
    @Autowired TransactionTemplate transactions;

    private UUID size42;
    private UUID size43;

    @BeforeEach
    void catalog() {
        Category shoes =
                categories.save(
                        Category.childOf(categories.save(Category.root("Men", 1)), "Shoes", 1));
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
        stockItems.save(StockItem.of(size42, 5));
        stockItems.save(StockItem.of(size43, 1));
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
    void cod_isConfirmed_stockIsTakenAtOnce_andCartIsEmptied() {
        Cookie cart = addToCart(null, size42, 2);

        MvcTestResult result = place(cart, "COD");

        assertThat(result).hasStatus(HttpStatus.CREATED);
        String number = read(result, "$.data.orderNumber");
        assertThat(number).matches("SS-\\d{4}-\\d{6}");
        assertThat(result.getResponse().getHeader(HttpHeaders.LOCATION))
                .isEqualTo("/api/v1/checkout/orders/" + number);
        var json = assertThat(result).bodyJson();
        json.extractingPath("$.data.status").isEqualTo("CONFIRMED_COD");
        json.extractingPath("$.data.total.amount").isEqualTo(1_830_000);
        json.extractingPath("$.data.reservationExpiresAt").isNull();
        json.doesNotHavePath("$.data.payment");
        assertThat(count("payment.payment")).isZero(); // nothing to collect online

        assertThat(orderRow(number)).isEqualTo("CONFIRMED_COD|1830000|2");
        assertThat(stock(size42)).isEqualTo("3|0"); // on_hand|reserved: sold right away (D-12)
        assertThat(holdStatus(number)).isEqualTo("COMMITTED");
        asyncTasks.awaitIdle(); // the cart is emptied after the response (REV-03)
        assertThat(cartCount(cart)).isZero();
    }

    /** TD-17: the customer goes on shopping in another tab while paying. */
    @Test
    void whatIsAddedAfterOrdering_staysInTheCart_whenThePaymentArrives() {
        Cookie cart = addToCart(null, size42, 2);
        String number = read(place(cart, "CARD"), "$.data.orderNumber");
        addToCart(cart, size42, 1);

        UUID orderId =
                jdbc.sql("SELECT id FROM ordering.orders WHERE order_number = ?")
                        .param(number)
                        .query(UUID.class)
                        .single();
        transactions.executeWithoutResult(status -> markOrderPaid.markPaid(orderId, "pi_1"));
        asyncTasks.awaitIdle();

        assertThat(cartCount(cart)).isEqualTo(1);
    }

    @Test
    void card_waitsForPayment_stockIsHeld_andCartIsKept() {
        Cookie cart = addToCart(null, size42, 1);

        MvcTestResult result = place(cart, "CARD");

        assertThat(result).hasStatus(HttpStatus.CREATED);
        String number = read(result, "$.data.orderNumber");
        assertThat(result).bodyJson().extractingPath("$.data.status").isEqualTo("PENDING_PAYMENT");
        assertThat(result).bodyJson().extractingPath("$.data.reservationExpiresAt").isNotNull();
        assertThat(stock(size42)).isEqualTo("5|1");
        assertThat(holdStatus(number)).isEqualTo("ACTIVE");
        // REV-07 Q-1: an order is a decision, however it is paid. The pair left the cart in the
        // same transaction; it comes back only if the order ends unpaid.
        assertThat(cartCount(cart)).isZero();
        // ADR-0012: the payment is opened with the order, in the same transaction
        assertThat(
                        jdbc.sql(
                                        "SELECT status || '|' || amount || '|' || currency FROM"
                                                + " payment.payment WHERE order_number = ?")
                                .param(number)
                                .query(String.class)
                                .single())
                .isEqualTo("AWAITING|930000|VND");
    }

    @Test
    void card_placingDoesNotCallTheProvider_thePaymentStepDoes_once() {
        Cookie cart = addToCart(null, size42, 1);
        MvcTestResult placed = place(cart, "CARD");
        String number = read(placed, "$.data.orderNumber");
        Cookie access = placed.getResponse().getCookie("order_access");
        // G4.06: the order commits without waiting for the provider; no secret in the stored reply
        assertThat(placed).bodyJson().doesNotHavePath("$.data.payment");
        assertThat(count("payment.payment_attempt")).isZero();
        assertThat(
                        jdbc.sql(
                                        "SELECT count(*) FROM common.idempotency_key WHERE"
                                                + " response_body LIKE '%secret%'")
                                .query(Long.class)
                                .single())
                .isZero();

        MvcTestResult first = startPayment(number, access);
        MvcTestResult again = startPayment(number, access);

        assertThat(first).hasStatusOk();
        // No STRIPE_SECRET_KEY in tests: the fake provider answers (M3 plan D-4).
        assertThat(first).bodyJson().extractingPath("$.data.provider").isEqualTo("FAKE");
        String secret = read(first, "$.data.clientSecret");
        assertThat(secret).startsWith("pi_fake_");
        assertThat(read(again, "$.data.clientSecret")).isEqualTo(secret);
        assertThat(
                        jdbc.sql(
                                        "SELECT a.position || '|' || a.provider || '|' || a.status"
                                            + " || '|' || (a.provider_ref LIKE 'pi_fake_%') FROM"
                                            + " payment.payment_attempt a JOIN payment.payment p ON"
                                            + " p.id = a.payment_id WHERE p.order_number = ?")
                                .param(number)
                                .query(String.class)
                                .single())
                .isEqualTo("1|FAKE|OPEN|true");
    }

    @Test
    void paymentStep_needsTheOrdersCookie_andACardOrder() {
        MvcTestResult card = place(addToCart(null, size42, 1), "CARD");
        MvcTestResult cod = place(addToCart(null, size42, 1), "COD");

        MvcTestResult withoutCookie = startPayment(read(card, "$.data.orderNumber"), null);
        MvcTestResult forCod =
                startPayment(
                        read(cod, "$.data.orderNumber"),
                        cod.getResponse().getCookie("order_access"));

        assertThat(withoutCookie).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(withoutCookie).bodyJson().extractingPath("$.code").isEqualTo("ORDER_NOT_FOUND");
        assertThat(forCod).hasStatus(HttpStatus.CONFLICT);
        assertThat(forCod).bodyJson().extractingPath("$.code").isEqualTo("ORDER_NOT_PAYABLE");
        assertThat(count("payment.payment_attempt")).isZero();
    }

    @Test
    void confirmationPage_opensWithTheCookieFromCheckout_only() {
        Cookie cart = addToCart(null, size42, 1);
        MvcTestResult placed = place(cart, "COD");
        String number = read(placed, "$.data.orderNumber");
        Cookie access = placed.getResponse().getCookie("order_access");
        assertThat(access).isNotNull();
        assertThat(access.isHttpOnly()).isTrue();
        assertThat(access.getPath()).isEqualTo("/api/v1/checkout/orders");
        assertThat(access.getMaxAge()).isEqualTo(3600);
        // Only the hash is stored (D-10).
        assertThat(
                        jdbc.sql(
                                        "SELECT access_token_hash FROM ordering.orders WHERE"
                                                + " order_number = ?")
                                .param(number)
                                .query(String.class)
                                .single())
                .hasSize(64)
                .isNotEqualTo(access.getValue());

        MvcTestResult page =
                mvc.get().uri("/api/v1/checkout/orders/" + number).cookie(access).exchange();

        assertThat(page).hasStatusOk();
        var json = assertThat(page).bodyJson();
        json.extractingPath("$.data.orderNumber").isEqualTo(number);
        json.extractingPath("$.data.status").isEqualTo("CONFIRMED_COD");
        json.extractingPath("$.data.lines[0].productName").isEqualTo("Evo Runner");
        json.extractingPath("$.data.total.amount").isEqualTo(930_000);

        assertThat(mvc.get().uri("/api/v1/checkout/orders/" + number).exchange())
                .hasStatus(HttpStatus.NOT_FOUND);
        assertThat(
                        mvc.get()
                                .uri("/api/v1/checkout/orders/" + number)
                                .cookie(new Cookie("order_access", "someone-else"))
                                .exchange())
                .hasStatus(HttpStatus.NOT_FOUND);
    }

    @Test
    void anotherOrdersCookie_doesNotOpenThisOrder() {
        MvcTestResult first = place(addToCart(null, size42, 1), "COD");
        MvcTestResult second = place(addToCart(null, size42, 1), "COD");

        MvcTestResult page =
                mvc.get()
                        .uri("/api/v1/checkout/orders/" + read(first, "$.data.orderNumber"))
                        .cookie(second.getResponse().getCookie("order_access"))
                        .exchange();

        assertThat(page).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(page).bodyJson().extractingPath("$.code").isEqualTo("ORDER_NOT_FOUND");
    }

    @Test
    void oneShortLine_rollsBackEverything_andListsTheShortSku() {
        Cookie cart = addToCart(null, size42, 1);
        addToCart(cart, size43, 2); // only 1 on hand

        MvcTestResult result = place(cart, "COD");

        assertThat(result).hasStatus(HttpStatus.CONFLICT);
        var json = assertThat(result).bodyJson();
        json.extractingPath("$.code").isEqualTo("INSUFFICIENT_STOCK");
        json.extractingPath("$.shortages[0].skuId").isEqualTo(size43.toString());
        json.extractingPath("$.shortages[0].available").isEqualTo(1);
        // FR-CHK-03: the line that had enough is not held either; no order, cart untouched
        assertThat(stock(size42)).isEqualTo("5|0");
        assertThat(count("ordering.orders")).isZero();
        assertThat(count("inventory.reservation")).isZero();
        assertThat(cartCount(cart)).isEqualTo(3);
    }

    /**
     * BD-12: the customer reads 1,830,000 ₫ on the summary, then the price rises before they press
     * "Place order". Nothing is placed or held, and they learn the new total; agreeing to it (a new
     * request with that total) places the order.
     */
    @Test
    void priceRisesAfterTheSummary_placesNothing_untilTheNewTotalIsAgreedTo() {
        Cookie cart = addToCart(null, size42, 2);
        String seen = QuotedTerms.of(quote(cart));
        jdbc.sql("UPDATE catalog.colorway SET list_price = 950000").update();

        MvcTestResult refused = place(cart, "COD", seen);

        assertThat(refused).hasStatus(HttpStatus.CONFLICT);
        var json = assertThat(refused).bodyJson();
        json.extractingPath("$.code").isEqualTo("PRICE_CHANGED");
        json.extractingPath("$.expectedTotal.amount").isEqualTo(1_830_000);
        json.extractingPath("$.total.amount").isEqualTo(1_930_000);
        json.extractingPath("$.total.currency").isEqualTo("VND");
        assertThat(count("ordering.orders")).isZero();
        assertThat(count("inventory.reservation")).isZero();
        assertThat(stock(size42)).isEqualTo("5|0");
        assertThat(cartCount(cart)).isEqualTo(2);

        // agreeing = the web shows the new summary, the customer presses "Place order" again
        MvcTestResult agreed = place(cart, "COD", QuotedTerms.of(quote(cart)));

        assertThat(agreed).hasStatus(HttpStatus.CREATED);
        assertThat(agreed).bodyJson().extractingPath("$.data.total.amount").isEqualTo(1_930_000);
    }

    @Test
    void withoutTheTotalSeen_isBadRequest() {
        Cookie cart = addToCart(null, size42, 1);

        MvcTestResult result =
                mvc.post()
                        .uri("/api/v1/checkout/orders")
                        .header("Idempotency-Key", UUID.randomUUID().toString())
                        .cookie(cart)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(
                                ORDER.formatted(
                                        "COD",
                                        "\"expectedTotal\": null, \"expectedCartVersion\": 0"))
                        .exchange();

        assertThat(result).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(result).bodyJson().extractingPath("$.code").isEqualTo("VALIDATION_FAILED");
        assertThat(count("ordering.orders")).isZero();
    }

    @Test
    void noCart_isConflictCartEmpty() {
        MvcTestResult result = place(null, "COD");

        assertThat(result).hasStatus(HttpStatus.CONFLICT);
        assertThat(result).bodyJson().extractingPath("$.code").isEqualTo("CART_EMPTY");
    }

    private Cookie addToCart(Cookie cart, UUID sku, int quantity) {
        var request =
                mvc.post()
                        .uri("/api/v1/cart/items")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"skuId\":\"" + sku + "\",\"quantity\":" + quantity + "}");
        if (cart != null) {
            request = request.cookie(cart);
        }
        MvcTestResult result = request.exchange();
        assertThat(result).hasStatusOk();
        Cookie issued = result.getResponse().getCookie("cart_id");
        return issued != null ? issued : cart;
    }

    /** Places the order for the total the summary shows right now, as the web does (BD-12). */
    private MvcTestResult place(Cookie cart, String paymentMethod) {
        return place(cart, paymentMethod, QuotedTerms.of(quote(cart)));
    }

    private MvcTestResult place(Cookie cart, String paymentMethod, String terms) {
        var request =
                mvc.post()
                        .uri("/api/v1/checkout/orders")
                        .header("Idempotency-Key", UUID.randomUUID().toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(ORDER.formatted(paymentMethod, terms));
        if (cart != null) {
            request = request.cookie(cart);
        }
        return request.exchange();
    }

    private MvcTestResult quote(Cookie cart) {
        var request =
                mvc.post()
                        .uri("/api/v1/checkout/quote")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"shippingMethod\":\"STANDARD\"}");
        if (cart != null) {
            request = request.cookie(cart);
        }
        return request.exchange();
    }

    private MvcTestResult startPayment(String number, Cookie access) {
        var request = mvc.post().uri("/api/v1/checkout/orders/" + number + "/payment");
        if (access != null) {
            request = request.cookie(access);
        }
        return request.exchange();
    }

    private int cartCount(Cookie cart) {
        MvcTestResult result = mvc.get().uri("/api/v1/cart/count").cookie(cart).exchange();
        return Integer.parseInt(read(result, "$.data.count"));
    }

    private static String read(MvcTestResult result, String path) {
        Object value =
                JsonPath.read(
                        new String(
                                result.getResponse().getContentAsByteArray(),
                                StandardCharsets.UTF_8),
                        path);
        return String.valueOf(value);
    }

    private String orderRow(String number) {
        return jdbc.sql(
                        "SELECT o.status || '|' || o.total || '|' || sum(l.quantity) FROM"
                                + " ordering.orders o JOIN ordering.order_line l ON l.order_id ="
                                + " o.id WHERE o.order_number = ? GROUP BY o.status, o.total")
                .param(number)
                .query(String.class)
                .single();
    }

    private String holdStatus(String number) {
        return jdbc.sql(
                        "SELECT r.status FROM inventory.reservation r JOIN ordering.orders o ON"
                                + " o.id = r.order_id WHERE o.order_number = ?")
                .param(number)
                .query(String.class)
                .single();
    }

    private String stock(UUID sku) {
        return jdbc.sql(
                        "SELECT on_hand || '|' || reserved FROM inventory.stock_item WHERE"
                                + " sku_id = ?")
                .param(sku)
                .query(String.class)
                .single();
    }

    private long count(String table) {
        return jdbc.sql("SELECT count(*) FROM " + table).query(Long.class).single();
    }
}
