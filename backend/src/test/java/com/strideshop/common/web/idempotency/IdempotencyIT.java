package com.strideshop.common.web.idempotency;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Currency;
import java.util.HexFormat;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import jakarta.servlet.http.Cookie;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import com.strideshop.catalog.domain.model.Category;
import com.strideshop.catalog.domain.model.Colorway;
import com.strideshop.catalog.domain.model.Gender;
import com.strideshop.catalog.domain.model.Product;
import com.strideshop.catalog.domain.model.ProductLine;
import com.strideshop.catalog.domain.model.Size;
import com.strideshop.catalog.infrastructure.adapter.CategoryPersistenceAdapter;
import com.strideshop.catalog.infrastructure.adapter.ProductPersistenceAdapter;
import com.strideshop.common.domain.model.Email;
import com.strideshop.common.domain.model.Money;
import com.strideshop.inventory.domain.model.StockItem;
import com.strideshop.inventory.infrastructure.adapter.StockItemPersistenceAdapter;
import com.strideshop.ordering.application.dto.PlaceOrderCommand;
import com.strideshop.ordering.application.dto.PlacedOrderView;
import com.strideshop.ordering.application.port.driving.PlaceOrderUseCase;
import com.strideshop.ordering.domain.model.PaymentMethod;
import com.strideshop.ordering.domain.model.ShippingAddress;
import com.strideshop.ordering.domain.model.ShippingMethod;
import com.strideshop.support.AsyncTasks;
import com.strideshop.support.IntegrationTest;

/**
 * ORD-04 on PostgreSQL through {@code POST /api/v1/checkout/orders} (FR-CHK-05): sending the same
 * order again never places a second one. Not {@code @Transactional}: the key is committed on its
 * own, outside the order's transaction.
 */
@IntegrationTest
class IdempotencyIT {

    private static final Currency VND = Currency.getInstance("VND");
    private static final String ORDER =
            """
            {"email": "guest@example.com",
             "shippingAddress": {"fullName": "Nguyen Van A", "phone": "0900000000",
                                 "line1": "1 Duong ABC", "ward": "Phuong 1", "province": "%s"},
             "shippingMethod": "STANDARD", "paymentMethod": "CARD",
             "expectedTotal": {"amount": 930000, "currency": "VND"},
             "expectedCartVersion": %d}
            """;
    private static final String ENDPOINT = "POST /api/v1/checkout/orders";

    @Autowired MockMvcTester mvc;
    @Autowired CategoryPersistenceAdapter categories;
    @Autowired ProductPersistenceAdapter products;
    @Autowired StockItemPersistenceAdapter stockItems;
    @Autowired IdempotencyStore store;
    @Autowired JdbcClient jdbc;
    @Autowired AsyncTasks asyncTasks;
    @Autowired PlaceOrderUseCase placeOrder;

    private UUID sku;
    private Cookie cart;
    private long quotedVersion;

    @BeforeEach
    void cartWithOnePair() {
        Category shoes = categories.save(Category.root("Shoes", 1));
        Product evo =
                Product.draft("Evo Runner", ProductLine.PERFORMANCE, Gender.MEN, shoes.getId());
        Colorway black =
                evo.addColorway(
                        "EVO1", "Midnight Black", Set.of("black"), Money.ofMinor(900_000, VND));
        black.addImage("https://cdn.example/EVO1/1.webp");
        sku = black.addSku(new Size("42", 420)).getId();
        evo.publish(Instant.parse("2026-01-01T00:00:00Z"));
        products.save(evo);
        stockItems.save(StockItem.of(sku, 10));
        MvcTestResult added =
                mvc.post()
                        .uri("/api/v1/cart/items")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"skuId\":\"" + sku + "\",\"quantity\":1}")
                        .exchange();
        cart = added.getResponse().getCookie("cart_id");
        // what the checkout page quoted, once: a resend sends the very same body (REV-07)
        quotedVersion =
                jdbc.sql("SELECT version FROM cart.cart WHERE id = ?")
                        .param(UUID.fromString(cart.getValue()))
                        .query(Long.class)
                        .single();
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
    void sameKeySameBody_returnsTheSameOrder_andHoldsStockOnce() {
        String key = UUID.randomUUID().toString();

        MvcTestResult first = place(key, "Ha Noi");
        MvcTestResult again = place(key, "Ha Noi");

        assertThat(first).hasStatus(HttpStatus.CREATED);
        assertThat(again).hasStatus(HttpStatus.CREATED);
        assertThat(again.getResponse().getHeader("Idempotent-Replayed")).isEqualTo("true");
        assertThat(first.getResponse().getHeader("Idempotent-Replayed")).isNull();
        assertThat(body(again)).isEqualTo(body(first));
        assertThat(again.getResponse().getContentType())
                .isEqualTo(first.getResponse().getContentType());
        assertThat(again.getResponse().getHeader("Location"))
                .isEqualTo(first.getResponse().getHeader("Location"));
        // ORD-05: a client that lost the first response still gets the order_access cookie.
        assertThat(again.getResponse().getCookie("order_access").getValue())
                .isEqualTo(first.getResponse().getCookie("order_access").getValue());
        assertThat(count("ordering.orders")).isOne();
        assertThat(count("payment.payment")).isOne();
        assertThat(reserved()).isOne();
    }

    /**
     * TD-14: the app dies after the order is committed, before the filter stores the response. Here
     * the order is placed without the filter around it; the key must already have its answer.
     */
    @Test
    void killedRightAfterTheCommit_aResendStillGetsTheOrder() {
        UUID key = UUID.randomUUID();
        Instant now = Instant.now();
        store.claim(
                key,
                ENDPOINT,
                sameBodyHash(),
                now,
                now.minusSeconds(86_400),
                now.minusSeconds(120));
        PlacedOrderView placed = placeWithoutTheFilter(key);

        MvcTestResult resend = place(key.toString(), "Ha Noi");

        assertThat(resend).hasStatus(HttpStatus.CREATED);
        assertThat(resend.getResponse().getHeader("Idempotent-Replayed")).isEqualTo("true");
        assertThat(resend)
                .bodyJson()
                .extractingPath("$.data.orderNumber")
                .isEqualTo(placed.orderNumber());
        assertThat(resend.getResponse().getCookie("order_access").getValue())
                .isEqualTo(placed.accessToken());
        assertThat(count("ordering.orders")).isOne();
    }

    /**
     * TD-14: an error after the commit must not free the key, or a resend places a second order.
     */
    @Test
    void answeredKey_isNeitherReleasedNorOverwritten() {
        UUID key = UUID.randomUUID();
        place(key.toString(), "Ha Noi");
        String stored = store.find(key, ENDPOINT).orElseThrow().responseBody();

        store.release(key, ENDPOINT);
        store.complete(key, ENDPOINT, 500, null, null, "{}", null, Instant.now());

        IdempotencyRecord record = store.find(key, ENDPOINT).orElseThrow();
        assertThat(record.responseStatus()).isEqualTo(201);
        assertThat(record.responseBody()).isEqualTo(stored);
    }

    @Test
    void sameKeyOtherBody_isUnprocessable_andPlacesNothing() {
        String key = UUID.randomUUID().toString();
        place(key, "Ha Noi");

        MvcTestResult other = place(key, "Da Nang");

        assertThat(other).hasStatus(HttpStatus.UNPROCESSABLE_CONTENT);
        assertThat(other).hasContentType(MediaType.APPLICATION_PROBLEM_JSON);
        assertThat(other).bodyJson().extractingPath("$.code").isEqualTo("IDEMPOTENCY_KEY_REUSED");
        assertThat(count("ordering.orders")).isOne();
    }

    @Test
    void missingKey_isBadRequest_andPlacesNothing() {
        MvcTestResult result = place(null, "Ha Noi");

        assertThat(result).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(result).hasContentType(MediaType.APPLICATION_PROBLEM_JSON);
        assertThat(result)
                .bodyJson()
                .extractingPath("$.code")
                .isEqualTo("IDEMPOTENCY_KEY_REQUIRED");
        assertThat(result).bodyJson().extractingPath("$.requestId").isNotNull();
        assertThat(count("ordering.orders")).isZero();
    }

    @Test
    void keyStillInProgress_isConflict_andPlacesNothing() {
        UUID key = UUID.randomUUID();
        Instant now = Instant.now();
        store.claim(
                key,
                ENDPOINT,
                sameBodyHash(),
                now,
                now.minusSeconds(86_400),
                now.minusSeconds(120));

        MvcTestResult result = place(key.toString(), "Ha Noi");

        assertThat(result).hasStatus(HttpStatus.CONFLICT);
        assertThat(result).bodyJson().extractingPath("$.code").isEqualTo("REQUEST_IN_PROGRESS");
        assertThat(count("ordering.orders")).isZero();
    }

    /**
     * REV-08: the app died while holding the key (no order: a placed order stores its answer in its
     * own transaction). After a few minutes a resend is processed again instead of a 409 for 24h.
     */
    @Test
    void keyAbandonedInProgress_isTakenOverByAResend_andPlacesOneOrder() {
        UUID key = UUID.randomUUID();
        Instant threeMinutesAgo = Instant.now().minusSeconds(180);
        store.claim(
                key,
                ENDPOINT,
                sameBodyHash(),
                threeMinutesAgo,
                threeMinutesAgo.minusSeconds(86_400),
                threeMinutesAgo.minusSeconds(120));

        MvcTestResult result = place(key.toString(), "Ha Noi");

        assertThat(result).hasStatus(HttpStatus.CREATED);
        assertThat(count("ordering.orders")).isOne();
        assertThat(place(key.toString(), "Ha Noi").getResponse().getHeader("Idempotent-Replayed"))
                .isEqualTo("true");
    }

    @Test
    void businessErrorIsReplayed_untilANewKeyIsUsed() {
        jdbc.sql("UPDATE inventory.stock_item SET on_hand = 0").update(); // sold out
        String key = UUID.randomUUID().toString();

        MvcTestResult first = place(key, "Ha Noi");
        jdbc.sql("UPDATE inventory.stock_item SET on_hand = 10").update();
        MvcTestResult again = place(key, "Ha Noi");
        MvcTestResult fresh = place(UUID.randomUUID().toString(), "Ha Noi");

        assertThat(first).hasStatus(HttpStatus.CONFLICT);
        assertThat(again).hasStatus(HttpStatus.CONFLICT);
        assertThat(again.getResponse().getHeader("Idempotent-Replayed")).isEqualTo("true");
        assertThat(fresh).hasStatus(HttpStatus.CREATED);
    }

    @Test
    void keyOlderThan24Hours_isForgotten() {
        UUID key = UUID.randomUUID();
        store.claim(
                key,
                ENDPOINT,
                "b".repeat(64),
                Instant.now().minusSeconds(25 * 3600),
                Instant.now().minusSeconds(49 * 3600),
                Instant.now().minusSeconds(25 * 3600 + 120));

        MvcTestResult result = place(key.toString(), "Ha Noi");

        assertThat(result).hasStatus(HttpStatus.CREATED);
    }

    /** The race the key exists for: many identical requests at once, exactly one wins. */
    @Test
    void parallelClaimsOfOneKey_exactlyOneWins() throws Exception {
        UUID key = UUID.randomUUID();
        CountDownLatch go = new CountDownLatch(1);
        List<Future<Boolean>> claims = new ArrayList<>();
        try (ExecutorService pool = Executors.newVirtualThreadPerTaskExecutor()) {
            for (int i = 0; i < 20; i++) {
                claims.add(
                        pool.submit(
                                () -> {
                                    go.await();
                                    Instant now = Instant.now();
                                    return store.claim(
                                            key,
                                            ENDPOINT,
                                            "c".repeat(64),
                                            now,
                                            now.minusSeconds(86_400),
                                            now.minusSeconds(120));
                                }));
            }
            go.countDown();
        }
        int winners = 0;
        for (Future<Boolean> claim : claims) {
            winners += claim.get() ? 1 : 0;
        }
        assertThat(winners).isOne();
    }

    private PlacedOrderView placeWithoutTheFilter(UUID key) {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setAttribute(
                IdempotentResponseRecorder.ATTRIBUTE,
                new IdempotentResponseRecorder.HeldKey(key, ENDPOINT));
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(request));
        try {
            return placeOrder.place(
                    new PlaceOrderCommand(
                            null,
                            UUID.fromString(cart.getValue()),
                            new Email("guest@example.com"),
                            new ShippingAddress(
                                    "Nguyen Van A",
                                    "0900000000",
                                    "1 Duong ABC",
                                    null,
                                    null,
                                    null,
                                    "Ha Noi"),
                            ShippingMethod.STANDARD,
                            PaymentMethod.CARD,
                            Money.ofMinor(930_000, VND),
                            jdbc.sql("SELECT version FROM cart.cart WHERE id = ?")
                                    .param(UUID.fromString(cart.getValue()))
                                    .query(Long.class)
                                    .single()));
        } finally {
            RequestContextHolder.resetRequestAttributes();
        }
    }

    private MvcTestResult place(String key, String province) {
        var request =
                mvc.post()
                        .uri("/api/v1/checkout/orders")
                        .cookie(cart)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(ORDER.formatted(province, quotedVersion));
        if (key != null) {
            request = request.header("Idempotency-Key", key);
        }
        return request.exchange();
    }

    /** What the filter stores for {@code place(key, "Ha Noi")}. */
    private String sameBodyHash() {
        try {
            byte[] body = ORDER.formatted("Ha Noi", quotedVersion).getBytes(StandardCharsets.UTF_8);
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(body));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    private static String body(MvcTestResult result) {
        return new String(result.getResponse().getContentAsByteArray(), StandardCharsets.UTF_8);
    }

    private long count(String table) {
        return jdbc.sql("SELECT count(*) FROM " + table).query(Long.class).single();
    }

    private int reserved() {
        return jdbc.sql("SELECT reserved FROM inventory.stock_item WHERE sku_id = ?")
                .param(sku)
                .query(Integer.class)
                .single();
    }
}
