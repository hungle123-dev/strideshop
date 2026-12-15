package com.strideshop.ordering.infrastructure.scheduler;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Currency;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import jakarta.servlet.http.Cookie;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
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
import com.strideshop.ordering.application.port.driving.ExpireOverdueOrdersUseCase;
import com.strideshop.ordering.application.port.driving.ExpireOverdueOrdersUseCase.ExpiryRun;
import com.strideshop.payment.application.dto.ProviderPaymentStatus;
import com.strideshop.payment.application.port.driven.PaymentProviderPort;
import com.strideshop.payment.infrastructure.adapter.FakePaymentProvider;
import com.strideshop.support.AsyncTasks;
import com.strideshop.support.IntegrationTest;
import com.strideshop.support.QuotedTotal;

/**
 * ORD-07 acceptance on PostgreSQL: real card orders (fake provider, no secret key in tests), the
 * clock pushed past the 15-minute hold by passing a later {@code now}, and what the job changes.
 * Not {@code @Transactional}: every step commits as in production; {@link #cleanUp()} deletes it.
 */
@IntegrationTest
class ReservationExpiryIT {

    private static final Currency VND = Currency.getInstance("VND");
    private static final Duration PAST_THE_HOLD = Duration.ofMinutes(16);
    private static final String CARD_ORDER =
            """
            {"email": "guest@example.com",
             "shippingAddress": {"fullName": "Nguyen Van A", "phone": "0900000000",
                                 "line1": "1 Duong ABC", "province": "Ha Noi"},
             "shippingMethod": "STANDARD", "paymentMethod": "%s",
             "expectedTotal": %s}
            """;

    @Autowired MockMvcTester mvc;
    @Autowired CategoryPersistenceAdapter categories;
    @Autowired ProductPersistenceAdapter products;
    @Autowired StockItemPersistenceAdapter stockItems;
    @Autowired ExpireOverdueOrdersUseCase expireOverdueOrders;
    @Autowired ReservationExpiryJob job;
    @Autowired PaymentProviderPort provider;
    @Autowired JdbcClient jdbc;
    @Autowired AsyncTasks asyncTasks;

    private UUID sku;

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
        sku = black.addSku(new Size("42", 420)).getId();
        evo.publish(Instant.parse("2026-01-01T00:00:00Z"));
        products.save(evo);
        stockItems.save(StockItem.of(sku, 5));
    }

    @AfterEach
    void cleanUp() {
        asyncTasks.awaitIdle();
        for (String table :
                new String[] {
                    "common.shedlock",
                    "payment.processed_provider_event",
                    "payment.payment",
                    "common.idempotency_key",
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

    @Nested
    class Expiry {

        @Test
        void unpaidPastTheHold_isExpired_itsAttemptCanceled_andTheUnitsComeBack() {
            CardOrder order = placeCardOrder(cartWithOneUnit(), true);
            assertThat(stock()).isEqualTo("5|1");

            ExpiryRun run = expireOverdue(PAST_THE_HOLD);

            assertThat(run).isEqualTo(new ExpiryRun(1, 0, 0, 0));
            assertThat(orderStatus(order)).isEqualTo("EXPIRED");
            assertThat(attemptStatus(order)).isEqualTo("CANCELED");
            assertThat(paymentStatus(order)).isEqualTo("CLOSED");
            assertThat(holdStatus(order)).isEqualTo("RELEASED");
            assertThat(stock()).isEqualTo("5|0");
            assertThat(movements("RELEASE")).isOne();
            assertThat(fake().status(null, order.ref())).isEqualTo(ProviderPaymentStatus.CANCELED);
        }

        @Test
        void stillWithinTheHold_isLeftAlone() {
            CardOrder order = placeCardOrder(cartWithOneUnit(), true);

            assertThat(expireOverdue(Duration.ofMinutes(10))).isEqualTo(new ExpiryRun(0, 0, 0, 0));
            assertThat(orderStatus(order)).isEqualTo("PENDING_PAYMENT");
            assertThat(stock()).isEqualTo("5|1");
        }

        @Test
        void neverOpenedThePaymentStep_isExpired_withoutAnAttempt() {
            CardOrder order = placeCardOrder(cartWithOneUnit(), false);
            assertThat(paymentStatus(order)).isEqualTo("AWAITING");

            assertThat(expireOverdue(PAST_THE_HOLD).expired()).isOne();
            assertThat(orderStatus(order)).isEqualTo("EXPIRED");
            assertThat(paymentStatus(order)).isEqualTo("CLOSED");
            assertThat(count("payment.payment_attempt")).isZero();
            assertThat(stock()).isEqualTo("5|0");
        }

        @Test
        void paidButTheWebhookNeverCame_isPaid_notExpired() {
            // ADR-0010: the job asks the provider before releasing anything
            CardOrder order = placeCardOrder(cartWithOneUnit(), true);
            fake().setStatus(order.ref(), ProviderPaymentStatus.SUCCEEDED);

            assertThat(expireOverdue(PAST_THE_HOLD)).isEqualTo(new ExpiryRun(0, 1, 0, 0));
            assertThat(orderStatus(order)).isEqualTo("PAID");
            assertThat(paymentStatus(order)).isEqualTo("PAID");
            assertThat(attemptStatus(order)).isEqualTo("SUCCEEDED");
            assertThat(holdStatus(order)).isEqualTo("COMMITTED");
            assertThat(stock()).isEqualTo("4|0");
            // a poll is not a provider event: the webhook, when it comes, is the first delivery
            assertThat(count("payment.processed_provider_event")).isZero();
        }

        @Test
        void processingAtTheProvider_isLeftForTheNextRun() {
            CardOrder order = placeCardOrder(cartWithOneUnit(), true);
            fake().setStatus(order.ref(), ProviderPaymentStatus.PROCESSING);

            assertThat(expireOverdue(PAST_THE_HOLD)).isEqualTo(new ExpiryRun(0, 0, 1, 0));
            assertThat(orderStatus(order)).isEqualTo("PENDING_PAYMENT");
            assertThat(paymentStatus(order)).isEqualTo("AWAITING");
            assertThat(attemptStatus(order)).isEqualTo("OPEN");
            assertThat(stock()).isEqualTo("5|1");

            fake().setStatus(order.ref(), ProviderPaymentStatus.OPEN);
            // deferred (REV-02): not asked again before the recheck delay
            assertThat(expireOverdue(PAST_THE_HOLD)).isEqualTo(new ExpiryRun(0, 0, 0, 0));
            assertThat(expireOverdue(PAST_THE_HOLD.plusMinutes(6)).expired()).isOne();
            assertThat(stock()).isEqualTo("5|0");
        }

        @Test
        void undecidedOrders_doNotCrowdOutTheOthers() {
            // REV-02: a full batch of undecided orders used to come back first on every run
            CardOrder stuck = placeCardOrder(cartWithOneUnit(), true);
            CardOrder other = placeCardOrder(cartWithOneUnit(), true);
            fake().setStatus(stuck.ref(), ProviderPaymentStatus.PROCESSING);
            Instant later = Instant.now().plus(PAST_THE_HOLD);

            assertThat(expireOverdueOrders.expireOverdue(later, 1))
                    .isEqualTo(new ExpiryRun(0, 0, 1, 0));
            assertThat(expireOverdueOrders.expireOverdue(later, 1))
                    .isEqualTo(new ExpiryRun(1, 0, 0, 0));
            assertThat(orderStatus(stuck)).isEqualTo("PENDING_PAYMENT");
            assertThat(orderStatus(other)).isEqualTo("EXPIRED");
        }

        @Test
        void concurrentRuns_releaseTheHoldOnce() throws Exception {
            placeCardOrder(cartWithOneUnit(), true);
            placeCardOrder(cartWithOneUnit(), true);
            assertThat(stock()).isEqualTo("5|2");

            int runs = 6;
            ExecutorService pool = Executors.newFixedThreadPool(runs);
            CountDownLatch start = new CountDownLatch(1);
            List<Future<ExpiryRun>> results = new ArrayList<>();
            try {
                for (int i = 0; i < runs; i++) {
                    results.add(
                            pool.submit(
                                    () -> {
                                        start.await();
                                        return expireOverdue(PAST_THE_HOLD);
                                    }));
                }
                start.countDown();
                int expired = 0;
                for (Future<ExpiryRun> result : results) {
                    expired += result.get(30, TimeUnit.SECONDS).expired();
                }
                assertThat(expired).isEqualTo(2);
            } finally {
                pool.shutdownNow();
            }

            assertThat(stock()).isEqualTo("5|0");
            assertThat(movements("RELEASE")).isEqualTo(2);
            assertThat(
                            jdbc.sql(
                                            "SELECT count(*) FROM ordering.orders WHERE status ="
                                                    + " 'EXPIRED'")
                                    .query(Long.class)
                                    .single())
                    .isEqualTo(2);
        }

        @Test
        void theJob_holdsALock_soASecondRunRightAfterIsSkipped() {
            CardOrder order = placeCardOrder(cartWithOneUnit(), true);
            // the job uses the real clock: move the hold into the past instead
            jdbc.sql(
                            "UPDATE inventory.reservation SET created_at = now() - interval '20"
                                    + " minutes', expires_at = now() - interval '5 minutes'")
                    .update();

            ExpiryRun first = job.run();
            ExpiryRun second = job.run(); // ShedLock: lockAtLeastFor keeps the lock for 10 s

            assertThat(first.expired()).isOne();
            assertThat(second).isNull();
            assertThat(orderStatus(order)).isEqualTo("EXPIRED");
            assertThat(
                            jdbc.sql(
                                            "SELECT count(*) FROM common.shedlock WHERE name ="
                                                    + " 'reservation-expiry'")
                                    .query(Long.class)
                                    .single())
                    .isOne();
        }
    }

    @Nested
    class SupersededOrder {

        @Test
        void placingAgainFromTheSameCart_cancelsTheOldOrder_andHoldsOnlyForTheNewOne() {
            Cookie cart = cartWithOneUnit();
            CardOrder old = placeCardOrder(cart, true);

            MvcTestResult again = place(cart, "COD");

            assertThat(again).hasStatus(HttpStatus.CREATED);
            assertThat(orderStatus(old)).isEqualTo("CANCELLED");
            assertThat(attemptStatus(old)).isEqualTo("CANCELED");
            assertThat(paymentStatus(old)).isEqualTo("CLOSED");
            assertThat(holdStatus(old)).isEqualTo("RELEASED");
            assertThat(lastNote(old)).isEqualTo("superseded by a new order");
            // COD takes the unit at once; the old hold is gone
            assertThat(stock()).isEqualTo("4|0");
            assertThat(fake().status(null, old.ref())).isEqualTo(ProviderPaymentStatus.CANCELED);
        }

        @Test
        void placingAnotherCardOrder_keepsOneHoldPerCart() {
            Cookie cart = cartWithOneUnit();
            CardOrder old = placeCardOrder(cart, false);

            CardOrder replacement = placeCardOrder(cart, false);

            assertThat(orderStatus(old)).isEqualTo("CANCELLED");
            assertThat(paymentStatus(old)).isEqualTo("CLOSED");
            assertThat(orderStatus(replacement)).isEqualTo("PENDING_PAYMENT");
            assertThat(paymentStatus(replacement)).isEqualTo("AWAITING");
            assertThat(stock()).isEqualTo("5|1");
        }

        @Test
        void oldOrderPaidMeanwhile_isA409_andTheOldOrderIsPaid() {
            Cookie cart = cartWithOneUnit();
            CardOrder old = placeCardOrder(cart, true);
            fake().setStatus(old.ref(), ProviderPaymentStatus.SUCCEEDED);

            MvcTestResult again = place(cart, "COD");

            assertThat(again).hasStatus(HttpStatus.CONFLICT);
            assertThat(again).bodyJson().extractingPath("$.code").isEqualTo("PREVIOUS_ORDER_PAID");
            assertThat(orderStatus(old)).isEqualTo("PAID");
            assertThat(stock()).isEqualTo("4|0");
            assertThat(count("ordering.orders")).isOne();
        }

        @Test
        void oldOrderProcessing_isA503_andNothingChanges() {
            Cookie cart = cartWithOneUnit();
            CardOrder old = placeCardOrder(cart, true);
            fake().setStatus(old.ref(), ProviderPaymentStatus.PROCESSING);

            MvcTestResult again = place(cart, "COD");

            assertThat(again).hasStatus(HttpStatus.SERVICE_UNAVAILABLE);
            assertThat(again)
                    .bodyJson()
                    .extractingPath("$.code")
                    .isEqualTo("PREVIOUS_ORDER_PAYMENT_PENDING");
            assertThat(orderStatus(old)).isEqualTo("PENDING_PAYMENT");
            assertThat(paymentStatus(old)).isEqualTo("AWAITING");
            assertThat(attemptStatus(old)).isEqualTo("OPEN");
            assertThat(stock()).isEqualTo("5|1");
        }

        @Test
        void newOrderShortOfStock_rollsBack_oldOrderWaitsWithADeadAttempt_andTheJobCleansIt() {
            Cookie cart = cartWithOneUnit();
            CardOrder old = placeCardOrder(cart, true);
            jdbc.sql("UPDATE inventory.stock_item SET on_hand = 3 WHERE sku_id = ?")
                    .param(sku)
                    .update();
            jdbc.sql("UPDATE cart.cart_line SET quantity = 5").update();

            MvcTestResult again = place(cart, "COD");

            assertThat(again).hasStatus(HttpStatus.CONFLICT);
            assertThat(again).bodyJson().extractingPath("$.code").isEqualTo("INSUFFICIENT_STOCK");
            assertThat(orderStatus(old)).isEqualTo("PENDING_PAYMENT");
            assertThat(holdStatus(old)).isEqualTo("ACTIVE");
            assertThat(stock()).isEqualTo("3|1");
            // the attempt was canceled before the transaction; closing the payment rolled back
            assertThat(attemptStatus(old)).isEqualTo("CANCELED");
            assertThat(paymentStatus(old)).isEqualTo("AWAITING");

            assertThat(expireOverdue(PAST_THE_HOLD).expired()).isOne();
            assertThat(orderStatus(old)).isEqualTo("EXPIRED");
            assertThat(paymentStatus(old)).isEqualTo("CLOSED");
            assertThat(stock()).isEqualTo("3|0");
        }
    }

    private record CardOrder(String number, String ref) {}

    private ExpiryRun expireOverdue(Duration later) {
        return expireOverdueOrders.expireOverdue(Instant.now().plus(later), 50);
    }

    private FakePaymentProvider fake() {
        return (FakePaymentProvider) provider;
    }

    private Cookie cartWithOneUnit() {
        MvcTestResult added =
                mvc.post()
                        .uri("/api/v1/cart/items")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"skuId\":\"" + sku + "\",\"quantity\":1}")
                        .exchange();
        return added.getResponse().getCookie("cart_id");
    }

    /** Places the order for the total the summary shows right now, as the web does (BD-12). */
    private MvcTestResult place(Cookie cart, String paymentMethod) {
        MvcTestResult quote =
                mvc.post()
                        .uri("/api/v1/checkout/quote")
                        .cookie(cart)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"shippingMethod\":\"STANDARD\"}")
                        .exchange();
        return mvc.post()
                .uri("/api/v1/checkout/orders")
                .header("Idempotency-Key", UUID.randomUUID().toString())
                .cookie(cart)
                .contentType(MediaType.APPLICATION_JSON)
                .content(CARD_ORDER.formatted(paymentMethod, QuotedTotal.of(quote)))
                .exchange();
    }

    private CardOrder placeCardOrder(Cookie cart, boolean startPayment) {
        MvcTestResult placed = place(cart, "CARD");
        assertThat(placed).hasStatus(HttpStatus.CREATED);
        String number = read(placed, "$.data.orderNumber");
        if (!startPayment) {
            return new CardOrder(number, null);
        }
        MvcTestResult payment =
                mvc.post()
                        .uri("/api/v1/checkout/orders/" + number + "/payment")
                        .cookie(placed.getResponse().getCookie("order_access"))
                        .exchange();
        assertThat(payment).hasStatusOk();
        String ref =
                jdbc.sql(
                                "SELECT a.provider_ref FROM payment.payment_attempt a JOIN"
                                        + " payment.payment p ON p.id = a.payment_id WHERE"
                                        + " p.order_number = ?")
                        .param(number)
                        .query(String.class)
                        .single();
        return new CardOrder(number, ref);
    }

    private String orderStatus(CardOrder order) {
        return jdbc.sql("SELECT status FROM ordering.orders WHERE order_number = ?")
                .param(order.number())
                .query(String.class)
                .single();
    }

    private String paymentStatus(CardOrder order) {
        return jdbc.sql("SELECT status FROM payment.payment WHERE order_number = ?")
                .param(order.number())
                .query(String.class)
                .single();
    }

    private String attemptStatus(CardOrder order) {
        return jdbc.sql("SELECT status FROM payment.payment_attempt WHERE provider_ref = ?")
                .param(order.ref())
                .query(String.class)
                .single();
    }

    private String holdStatus(CardOrder order) {
        return jdbc.sql(
                        "SELECT r.status FROM inventory.reservation r JOIN ordering.orders o ON"
                                + " o.id = r.order_id WHERE o.order_number = ?")
                .param(order.number())
                .query(String.class)
                .single();
    }

    private String lastNote(CardOrder order) {
        return jdbc.sql(
                        "SELECT h.note FROM ordering.order_status_history h JOIN ordering.orders"
                                + " o ON o.id = h.order_id WHERE o.order_number = ? ORDER BY"
                                + " h.position DESC LIMIT 1")
                .param(order.number())
                .query(String.class)
                .single();
    }

    private String stock() {
        return jdbc.sql(
                        "SELECT on_hand || '|' || reserved FROM inventory.stock_item WHERE"
                                + " sku_id = ?")
                .param(sku)
                .query(String.class)
                .single();
    }

    private long movements(String reason) {
        return jdbc.sql("SELECT count(*) FROM inventory.inventory_movement WHERE reason = ?")
                .param(reason)
                .query(Long.class)
                .single();
    }

    private long count(String table) {
        return jdbc.sql("SELECT count(*) FROM " + table).query(Long.class).single();
    }

    private static String read(MvcTestResult result, String path) {
        return String.valueOf(
                JsonPath.<Object>read(
                        new String(
                                result.getResponse().getContentAsByteArray(),
                                StandardCharsets.UTF_8),
                        path));
    }
}
