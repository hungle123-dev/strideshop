package com.strideshop.payment.infrastructure.restapi;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.charset.StandardCharsets;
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
import com.strideshop.payment.application.dto.ProviderEventCommand;
import com.strideshop.payment.application.port.driven.PaymentProviderPort;
import com.strideshop.payment.application.port.driving.HandleProviderEventUseCase;
import com.strideshop.payment.application.port.driving.RetryPendingRefundsUseCase;
import com.strideshop.payment.application.port.driving.RetryPendingRefundsUseCase.RefundRun;
import com.strideshop.payment.infrastructure.adapter.FakePaymentProvider;
import com.strideshop.support.AsyncTasks;
import com.strideshop.support.IntegrationTest;

/**
 * ORD-06 acceptance on PostgreSQL, through HTTP: a card order, a webhook signed like Stripe signs
 * it (secret from application-test.yml), and what it changes. Not {@code @Transactional}: every
 * step commits, as in production, and {@link #cleanUp()} deletes it.
 */
@IntegrationTest
class StripeWebhookIT {

    private static final Currency VND = Currency.getInstance("VND");
    private static final String URL = "/api/v1/webhooks/stripe";
    private static final String CARD_ORDER =
            """
            {"email": "guest@example.com",
             "shippingAddress": {"fullName": "Nguyen Van A", "phone": "0900000000",
                                 "line1": "1 Duong ABC", "ward": "Phuong 1", "province": "Ha Noi"},
             "shippingMethod": "STANDARD", "paymentMethod": "CARD",
             "expectedTotal": {"amount": 930000, "currency": "VND"},
             "expectedCartVersion": %d}
            """;

    @Autowired MockMvcTester mvc;
    @Autowired CategoryPersistenceAdapter categories;
    @Autowired ProductPersistenceAdapter products;
    @Autowired StockItemPersistenceAdapter stockItems;
    @Autowired HandleProviderEventUseCase handleProviderEvent;
    @Autowired JdbcClient jdbc;
    @Autowired AsyncTasks asyncTasks;
    @Autowired PaymentProviderPort provider;
    @Autowired RetryPendingRefundsUseCase retryRefunds;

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
                    "payment.processed_provider_event",
                    "payment.late_refund",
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

    @Test
    void succeeded_paysTheOrder_takesTheStock_andEmptiesTheCart() {
        CardOrder order = placeCardOrderAndStartPayment();
        assertThat(stock()).isEqualTo("5|1");

        MvcTestResult result = deliver(StripeTestEvents.succeeded("evt_paid", order.ref()));

        assertThat(result).hasStatusOk();
        assertThat(orderStatus(order)).isEqualTo("PAID");
        assertThat(paymentStatus(order)).isEqualTo("PAID");
        assertThat(attemptStatus(order)).isEqualTo("SUCCEEDED");
        assertThat(stock()).isEqualTo("4|0"); // on_hand and reserved both down (ADR-0005)
        assertThat(holdStatus(order)).isEqualTo("COMMITTED");
        asyncTasks.awaitIdle();
        assertThat(cartCount(order.cart())).isZero(); // after commit, through the outbox (D-6)
        assertThat(count("payment.processed_provider_event")).isOne();
        assertThat(
                        jdbc.sql(
                                        "SELECT payment_ref FROM ordering.orders WHERE"
                                                + " order_number = ?")
                                .param(order.number())
                                .query(String.class)
                                .single())
                .isEqualTo(order.ref());
    }

    @Test
    void sameEventDeliveredTwice_changesStateOnce() {
        CardOrder order = placeCardOrderAndStartPayment();
        String event = StripeTestEvents.succeeded("evt_twice", order.ref());
        deliver(event);
        long history = historyRows(order);

        MvcTestResult again = deliver(event);

        assertThat(again).hasStatusOk();
        assertThat(stock()).isEqualTo("4|0");
        assertThat(historyRows(order)).isEqualTo(history);
        assertThat(count("payment.processed_provider_event")).isOne();
    }

    @Test
    void sameEventDeliveredConcurrently_isProcessedByOneDeliveryOnly() throws Exception {
        CardOrder order = placeCardOrderAndStartPayment();
        ProviderEventCommand command =
                new ProviderEventCommand(
                        "evt_race",
                        "payment_intent.succeeded",
                        ProviderEventCommand.Kind.SUCCEEDED,
                        order.ref(),
                        null);
        int deliveries = 6;
        ExecutorService pool = Executors.newFixedThreadPool(deliveries);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<?>> results = new ArrayList<>();
        try {
            for (int i = 0; i < deliveries; i++) {
                results.add(
                        pool.submit(
                                () -> {
                                    start.await();
                                    handleProviderEvent.handle(command);
                                    return null;
                                }));
            }
            start.countDown();
            for (Future<?> result : results) {
                result.get(30, TimeUnit.SECONDS); // none of them fails
            }
        } finally {
            pool.shutdownNow();
        }

        assertThat(orderStatus(order)).isEqualTo("PAID");
        assertThat(stock()).isEqualTo("4|0");
        assertThat(
                        jdbc.sql(
                                        "SELECT count(*) FROM inventory.inventory_movement WHERE"
                                                + " reason = 'COMMIT'")
                                .query(Long.class)
                                .single())
                .isOne();
    }

    @Test
    void wrongSignature_is400_andTouchesNothing() {
        CardOrder order = placeCardOrderAndStartPayment();
        String body = StripeTestEvents.succeeded("evt_forged", order.ref());

        MvcTestResult result =
                mvc.post()
                        .uri(URL)
                        .contentType(MediaType.APPLICATION_JSON)
                        .header(
                                "Stripe-Signature",
                                StripeTestEvents.sign(
                                        body,
                                        "whsec_attacker",
                                        com.stripe.net.Webhook.Util.getTimeNow()))
                        .content(body)
                        .exchange();

        assertThat(result).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(result)
                .bodyJson()
                .extractingPath("$.code")
                .isEqualTo("INVALID_WEBHOOK_SIGNATURE");
        assertThat(orderStatus(order)).isEqualTo("PENDING_PAYMENT");
        assertThat(stock()).isEqualTo("5|1");
        assertThat(count("payment.processed_provider_event")).isZero();
    }

    @Test
    void paymentFailed_leavesTheOrderWaiting() {
        CardOrder order = placeCardOrderAndStartPayment();

        MvcTestResult result =
                deliver(StripeTestEvents.failed("evt_declined", order.ref(), "card_declined"));

        assertThat(result).hasStatusOk();
        assertThat(orderStatus(order)).isEqualTo("PENDING_PAYMENT");
        assertThat(paymentStatus(order)).isEqualTo("AWAITING");
        assertThat(attemptStatus(order)).isEqualTo("OPEN");
        assertThat(stock()).isEqualTo("5|1");
        // REV-07 Q-1: the pair is in the order, not in the cart; the customer tries the card again
        assertThat(cartCount(order.cart())).isZero();
    }

    @Test
    void unknownPaymentIntent_is500_soStripeRetries_andIsNotMarkedProcessed() {
        MvcTestResult result = deliver(StripeTestEvents.succeeded("evt_early", "pi_unknown"));

        assertThat(result).hasStatus(HttpStatus.INTERNAL_SERVER_ERROR);
        assertThat(count("payment.processed_provider_event")).isZero();
    }

    @Test
    void moneyAfterTheOrderEnded_isRefunded_andTheOrderStaysExpired() {
        CardOrder order = placeCardOrderAndStartPayment();
        // The order ended while its attempt stayed open: data from before V14, or an attempt
        // whose cancel failed right after the order closed (ADR-0012). Set up here by hand.
        expireLeavingTheAttemptOpen(order);

        MvcTestResult result = deliver(StripeTestEvents.succeeded("evt_late", order.ref()));

        assertThat(result).hasStatusOk();
        // BD-11, ADR-0010: fake provider "refunds", the attempt records it, the order is untouched
        assertThat(attemptStatus(order)).isEqualTo("REFUNDED");
        assertThat(paymentStatus(order)).isEqualTo("CLOSED");
        assertThat(orderStatus(order)).isEqualTo("EXPIRED");
        assertThat(stock()).isEqualTo("5|0"); // not sold again
        // the late money changes nothing in the cart: the order was closed by hand here, so its
        // pair was never put back (closing does that, ReservationExpiryIT)
        assertThat(cartCount(order.cart())).isZero();
        assertThat(count("payment.processed_provider_event")).isZero();

        assertThat(deliver(StripeTestEvents.succeeded("evt_late", order.ref()))).hasStatusOk();
        assertThat(attemptStatus(order)).isEqualTo("REFUNDED");
        assertThat(count("payment.late_refund")).isZero();
    }

    /**
     * REV-08: Stripe redelivers a webhook for three days at most. The debt is written with the
     * money, so when the refund keeps failing and the redeliveries stop, the refund job still finds
     * it.
     */
    @Test
    void lateMoney_refundFailing_isOwedInTheDatabase_andTheJobRefundsItAfterTheWebhookGaveUp() {
        CardOrder order = placeCardOrderAndStartPayment();
        expireLeavingTheAttemptOpen(order);
        FakePaymentProvider fake = (FakePaymentProvider) provider;
        fake.failRefunds(true);
        try {
            MvcTestResult result = deliver(StripeTestEvents.succeeded("evt_late", order.ref()));

            // not 2xx: Stripe redelivers while it still does
            assertThat(result).hasStatus(HttpStatus.SERVICE_UNAVAILABLE);
            assertThat(attemptStatus(order)).isEqualTo("SUCCEEDED");
            assertThat(count("payment.late_refund")).isOne();
        } finally {
            fake.failRefunds(false);
        }

        assertThat(retryRefunds.retryPending(50)).isEqualTo(new RefundRun(1, 0, 0));
        assertThat(attemptStatus(order)).isEqualTo("REFUNDED");
        assertThat(paymentStatus(order)).isEqualTo("CLOSED");
        assertThat(count("payment.late_refund")).isZero();
        assertThat(retryRefunds.retryPending(50)).isEqualTo(new RefundRun(0, 0, 0));
    }

    @Test
    void otherEventTypes_areAcknowledged_andIgnored() {
        String body =
                StripeTestEvents.event(
                        "evt_other",
                        "charge.updated",
                        "{\"id\": \"ch_1\", \"object\": \"charge\"}");

        assertThat(deliver(body)).hasStatusOk();
        assertThat(count("payment.processed_provider_event")).isZero();
    }

    private record CardOrder(String number, String ref, Cookie cart) {}

    private CardOrder placeCardOrderAndStartPayment() {
        MvcTestResult added =
                mvc.post()
                        .uri("/api/v1/cart/items")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"skuId\":\"" + sku + "\",\"quantity\":1}")
                        .exchange();
        Cookie cart = added.getResponse().getCookie("cart_id");
        MvcTestResult placed =
                mvc.post()
                        .uri("/api/v1/checkout/orders")
                        .header("Idempotency-Key", UUID.randomUUID().toString())
                        .cookie(cart)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(
                                CARD_ORDER.formatted(
                                        jdbc.sql("SELECT version FROM cart.cart WHERE id = ?")
                                                .param(UUID.fromString(cart.getValue()))
                                                .query(Long.class)
                                                .single()))
                        .exchange();
        assertThat(placed).hasStatus(HttpStatus.CREATED);
        String number = read(placed, "$.data.orderNumber");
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
        return new CardOrder(number, ref, cart);
    }

    private MvcTestResult deliver(String body) {
        return mvc.post()
                .uri(URL)
                .contentType(MediaType.APPLICATION_JSON)
                .header("Stripe-Signature", StripeTestEvents.sign(body))
                .content(body)
                .exchange();
    }

    private void expireLeavingTheAttemptOpen(CardOrder order) {
        jdbc.sql("UPDATE ordering.orders SET status = 'EXPIRED' WHERE order_number = ?")
                .param(order.number())
                .update();
        jdbc.sql("UPDATE payment.payment SET status = 'CLOSED' WHERE order_number = ?")
                .param(order.number())
                .update();
        jdbc.sql(
                        "UPDATE inventory.reservation SET status = 'RELEASED' WHERE order_id ="
                                + " (SELECT id FROM ordering.orders WHERE order_number = ?)")
                .param(order.number())
                .update();
        jdbc.sql("UPDATE inventory.stock_item SET reserved = reserved - 1 WHERE sku_id = ?")
                .param(sku)
                .update();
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

    private long historyRows(CardOrder order) {
        return jdbc.sql(
                        "SELECT count(*) FROM ordering.order_status_history h JOIN ordering.orders"
                                + " o ON o.id = h.order_id WHERE o.order_number = ?")
                .param(order.number())
                .query(Long.class)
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

    private int cartCount(Cookie cart) {
        MvcTestResult result = mvc.get().uri("/api/v1/cart/count").cookie(cart).exchange();
        return Integer.parseInt(read(result, "$.data.count"));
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
