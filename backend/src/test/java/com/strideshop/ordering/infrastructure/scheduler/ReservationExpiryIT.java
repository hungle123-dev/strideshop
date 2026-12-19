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
import com.strideshop.cart.application.dto.MergeCartCommand;
import com.strideshop.cart.application.port.driven.CartRepositoryPort;
import com.strideshop.cart.application.port.driving.MergeCartUseCase;
import com.strideshop.cart.domain.model.Cart;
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
import com.strideshop.support.QuotedTerms;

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
                                 "line1": "1 Duong ABC", "ward": "Phuong 1", "province": "Ha Noi"},
             "shippingMethod": "STANDARD", "paymentMethod": "%s",
             %s}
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
    @Autowired MergeCartUseCase mergeCart;
    @Autowired CartRepositoryPort carts;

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
                    "cart.merged_cart",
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

    /**
     * REV-07 (Q-1, B-7): the items leave the cart when the order is placed, card or cash. An unpaid
     * order is a purchase not finished, not a cart; when it ends unpaid the items come back.
     */
    @Nested
    class UnpaidOrderEnds {

        @Test
        void whileACardOrderWaits_theCartIsEmpty_soNothingCanBeOrderedTwice() {
            Cookie cart = cartWithOneUnit();
            CardOrder waiting = placeCardOrder(cart, true);

            MvcTestResult again = place(cart, "COD");

            assertThat(again).hasStatus(HttpStatus.CONFLICT);
            assertThat(again).bodyJson().extractingPath("$.code").isEqualTo("CART_EMPTY");
            assertThat(orderStatus(waiting)).isEqualTo("PENDING_PAYMENT");
            assertThat(stock()).isEqualTo("5|1");
        }

        @Test
        void expired_putsItsUnitBackInTheCart_andTheShopperCanOrderItAgain() {
            Cookie cart = cartWithOneUnit();
            CardOrder expired = placeCardOrder(cart, true);
            assertThat(cartUnits(cart)).isZero();

            expireOverdue(PAST_THE_HOLD);

            assertThat(orderStatus(expired)).isEqualTo("EXPIRED");
            assertThat(cartUnits(cart)).isOne();
            MvcTestResult again = place(cart, "COD");
            assertThat(again).hasStatus(HttpStatus.CREATED);
            assertThat(stock()).isEqualTo("4|0");
        }
    }

    /** REV-08: the cart says why it changed, and a guest who signed in still gets the items. */
    @Nested
    class ItemsComeBack {

        @Test
        void theCart_saysWhichOrderPutTheItemsBack() {
            Cookie cart = cartWithOneUnit();
            CardOrder expired = placeCardOrder(cart, true);

            expireOverdue(PAST_THE_HOLD);

            MvcTestResult shown = mvc.get().uri("/api/v1/cart").cookie(cart).exchange();
            assertThat(shown)
                    .bodyJson()
                    .extractingPath("$.data.restored.orderNumber")
                    .isEqualTo(expired.number());
            assertThat(shown).bodyJson().extractingPath("$.data.restored.capped").isEqualTo(false);
        }

        @Test
        void guestSignedInAndTheCartWasMerged_itemsGoToTheAccountsCart() {
            Cookie cart = cartWithOneUnit();
            CardOrder expired = placeCardOrder(cart, true);
            UUID customer = UUID.randomUUID();
            carts.save(Cart.forCustomer(customer, Instant.now()));
            // signing in: the (now empty) guest cart is merged into the account's and deleted
            mergeCart.merge(new MergeCartCommand(customer, UUID.fromString(cart.getValue())));
            assertThat(
                            jdbc.sql("SELECT count(*) FROM cart.cart WHERE id = ?")
                                    .param(UUID.fromString(cart.getValue()))
                                    .query(Long.class)
                                    .single())
                    .isZero();

            expireOverdue(PAST_THE_HOLD);

            assertThat(orderStatus(expired)).isEqualTo("EXPIRED");
            Cart mine = carts.findByCustomerId(customer).orElseThrow();
            assertThat(mine.quantityOf(sku)).isOne();
            assertThat(mine.getRestoredFrom()).isEqualTo(expired.number());
        }
    }

    private record CardOrder(String number, String ref) {}

    private ExpiryRun expireOverdue(Duration later) {
        return expireOverdueOrders.expireOverdue(Instant.now().plus(later), 50);
    }

    private FakePaymentProvider fake() {
        return (FakePaymentProvider) provider;
    }

    private long cartUnits(Cookie cart) {
        return jdbc.sql("SELECT coalesce(sum(quantity), 0) FROM cart.cart_line WHERE cart_id = ?")
                .param(UUID.fromString(cart.getValue()))
                .query(Long.class)
                .single();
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
                .content(CARD_ORDER.formatted(paymentMethod, QuotedTerms.of(quote)))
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
