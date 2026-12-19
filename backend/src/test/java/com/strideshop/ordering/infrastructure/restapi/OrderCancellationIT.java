package com.strideshop.ordering.infrastructure.restapi;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.locks.LockSupport;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;
import org.springframework.transaction.support.TransactionTemplate;

import com.strideshop.cart.application.dto.AddCartItemCommand;
import com.strideshop.cart.application.dto.CartOwner;
import com.strideshop.cart.application.port.driving.AddCartItemUseCase;
import com.strideshop.catalog.domain.model.Category;
import com.strideshop.catalog.domain.model.Colorway;
import com.strideshop.catalog.domain.model.Gender;
import com.strideshop.catalog.domain.model.Product;
import com.strideshop.catalog.domain.model.ProductLine;
import com.strideshop.catalog.domain.model.Size;
import com.strideshop.catalog.infrastructure.adapter.CategoryPersistenceAdapter;
import com.strideshop.catalog.infrastructure.adapter.ProductPersistenceAdapter;
import com.strideshop.common.domain.error.ResourceConflictException;
import com.strideshop.common.domain.model.Email;
import com.strideshop.common.domain.model.Money;
import com.strideshop.inventory.application.port.driving.LockStockUseCase;
import com.strideshop.inventory.domain.model.StockItem;
import com.strideshop.inventory.infrastructure.adapter.StockItemPersistenceAdapter;
import com.strideshop.ordering.application.dto.OrderViewer;
import com.strideshop.ordering.application.dto.PlaceOrderCommand;
import com.strideshop.ordering.application.port.driven.OrderRepositoryPort;
import com.strideshop.ordering.application.port.driving.CancelOrderUseCase;
import com.strideshop.ordering.application.port.driving.PlaceOrderUseCase;
import com.strideshop.ordering.application.port.driving.StartCardPaymentUseCase;
import com.strideshop.ordering.domain.model.Order;
import com.strideshop.ordering.domain.model.OrderNumber;
import com.strideshop.ordering.domain.model.PaymentMethod;
import com.strideshop.ordering.domain.model.ShippingAddress;
import com.strideshop.ordering.domain.model.ShippingMethod;
import com.strideshop.payment.application.dto.ProviderEventCommand;
import com.strideshop.payment.application.dto.ProviderPaymentStatus;
import com.strideshop.payment.application.dto.RefundOutcome;
import com.strideshop.payment.application.port.driven.PaymentProviderPort;
import com.strideshop.payment.application.port.driving.HandleProviderEventUseCase;
import com.strideshop.payment.application.port.driving.RetryPendingRefundsUseCase;
import com.strideshop.payment.application.port.driving.RetryPendingRefundsUseCase.RefundRun;
import com.strideshop.payment.infrastructure.adapter.FakePaymentProvider;
import com.strideshop.payment.infrastructure.scheduler.RefundRetryJob;
import com.strideshop.support.AsyncTasks;
import com.strideshop.support.IntegrationTest;
import com.zaxxer.hikari.HikariDataSource;

/**
 * ORD-09 acceptance on PostgreSQL (FR-ORD-06, M4 plan D-8, D-9, ADR-0013): a member cancels; the
 * units come back once, a paid order's money comes back once, also when the provider fails while
 * cancelling and when two requests race. Card payments run on the fake provider; a payment is
 * confirmed as the webhook would confirm it. Not {@code @Transactional}: every step commits as in
 * production; {@link #cleanUp()} deletes it.
 */
@IntegrationTest
class OrderCancellationIT {

    private static final String ORDERS = "/api/v1/orders/";
    private static final int STOCK = 100;
    private static final UUID STAFF = UUID.randomUUID();

    @Autowired MockMvcTester mvc;
    @Autowired JwtEncoder encoder;
    @Autowired CategoryPersistenceAdapter categories;
    @Autowired ProductPersistenceAdapter products;
    @Autowired StockItemPersistenceAdapter stockItems;
    @Autowired AddCartItemUseCase addToCart;
    @Autowired PlaceOrderUseCase placeOrder;
    @Autowired StartCardPaymentUseCase startCardPayment;
    @Autowired HandleProviderEventUseCase providerEvents;
    @Autowired CancelOrderUseCase cancelOrder;
    @Autowired OrderRepositoryPort orders;
    @Autowired LockStockUseCase lockStock;
    @Autowired RefundRetryJob refundJob;
    @Autowired RetryPendingRefundsUseCase retryPendingRefunds;
    @Autowired PaymentProviderPort provider;
    @Autowired TransactionTemplate transactions;
    @Autowired HikariDataSource hikari;
    @Autowired JdbcClient jdbc;
    @Autowired AsyncTasks asyncTasks;

    private final UUID lan = UUID.randomUUID();
    private UUID sku;

    @BeforeEach
    void catalog() {
        Category shoes = categories.save(Category.root("Shoes", 1));
        Product evo =
                Product.draft("Evo Runner", ProductLine.PERFORMANCE, Gender.MEN, shoes.getId());
        Colorway black =
                evo.addColorway(
                        "EVO1",
                        "Midnight Black",
                        Set.of("black"),
                        Money.ofMinor(900_000, java.util.Currency.getInstance("VND")));
        black.addImage("https://cdn.example/EVO1/1.webp");
        sku = black.addSku(new Size("42", 420)).getId();
        evo.publish(Instant.parse("2026-01-01T00:00:00Z"));
        products.save(evo);
        stockItems.save(StockItem.of(sku, STOCK));
    }

    @AfterEach
    void cleanUp() {
        fake().failRefunds(false);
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
    class Cancel {

        @Test
        void codOrder_isCancelled_andItsUnitsComeBack() {
            String number = codOrder(lan, 2);
            assertThat(stock()).isEqualTo((STOCK - 2) + "|0");
            assertThat(soldCount()).isEqualTo(2);

            MvcTestResult cancelled = cancel(lan, number);

            assertThat(cancelled).hasStatusOk();
            var json = assertThat(cancelled).bodyJson();
            json.extractingPath("$.data.status").isEqualTo("CANCELLED");
            json.extractingPath("$.data.refundStatus").isEqualTo("NONE");
            json.extractingPath("$.data.statusHistory[*].status")
                    .asArray()
                    .containsExactly("PENDING_PAYMENT", "CONFIRMED_COD", "CANCELLED");
            assertThat(stock()).isEqualTo(STOCK + "|0");
            assertThat(holdStatus(number)).isEqualTo("RETURNED");
            assertThat(movements("RESTOCK")).isOne();
            assertThat(
                            jdbc.sql(
                                            "SELECT delta_on_hand FROM"
                                                    + " inventory.inventory_movement WHERE reason ="
                                                    + " 'RESTOCK'")
                                    .query(Integer.class)
                                    .single())
                    .isEqualTo(2);
            assertThat(lastNote(number)).isEqualTo("cancelled by customer");
            assertThat(soldCount()).isZero();
        }

        @Test
        void paidOrder_isCancelled_andRefundedRightAway() {
            CardOrder order = paidOrder(lan);
            assertThat(stock()).isEqualTo((STOCK - 1) + "|0");
            assertThat(soldCount()).isOne();

            MvcTestResult cancelled = cancel(lan, order.number());

            assertThat(cancelled).hasStatusOk();
            assertThat(cancelled).bodyJson().extractingPath("$.data.status").isEqualTo("CANCELLED");
            assertThat(cancelled)
                    .bodyJson()
                    .extractingPath("$.data.refundStatus")
                    .isEqualTo("REFUNDED");
            assertThat(fake().refundsOf(order.ref())).isOne();
            assertThat(paymentStatus(order.number())).isEqualTo("REFUNDED");
            assertThat(attemptStatus(order.ref())).isEqualTo("REFUNDED");
            assertThat(stock()).isEqualTo(STOCK + "|0");
            assertThat(holdStatus(order.number())).isEqualTo("RETURNED");
            assertThat(retryRefunds()).isEqualTo(new RefundRun(0, 0, 0));
            assertThat(soldCount()).isZero();
        }

        @Test
        void providerDownWhileCancelling_orderStaysCancelled_andTheJobRefundsLater() {
            CardOrder order = paidOrder(lan);
            fake().failRefunds(true);

            MvcTestResult cancelled = cancel(lan, order.number());

            assertThat(cancelled).hasStatusOk();
            assertThat(cancelled).bodyJson().extractingPath("$.data.status").isEqualTo("CANCELLED");
            assertThat(cancelled)
                    .bodyJson()
                    .extractingPath("$.data.refundStatus")
                    .isEqualTo("PENDING");
            assertThat(paymentStatus(order.number())).isEqualTo("PAID");
            assertThat(stock()).isEqualTo(STOCK + "|0");
            assertThat(fake().refundsOf(order.ref())).isZero();

            // still down on the next run: nothing lost, still owed
            assertThat(retryRefunds()).isEqualTo(new RefundRun(0, 0, 1));
            // PAY-01: khoản hỏng được hẹn lại, không bị hỏi lại ngay phút sau
            assertThat(
                            jdbc.sql(
                                            "SELECT refund_failures FROM payment.payment WHERE"
                                                    + " order_number = ?")
                                    .param(order.number())
                                    .query(Integer.class)
                                    .single())
                    .isOne();
            fake().failRefunds(false);

            assertThat(retryRefunds()).isEqualTo(new RefundRun(1, 0, 0));
            assertThat(fake().refundsOf(order.ref())).isOne();
            assertThat(paymentStatus(order.number())).isEqualTo("REFUNDED");
            assertThat(get(lan, order.number()))
                    .bodyJson()
                    .extractingPath("$.data.refundStatus")
                    .isEqualTo("REFUNDED");
            assertThat(retryRefunds()).isEqualTo(new RefundRun(0, 0, 0));
            assertThat(movements("RESTOCK")).isOne();
        }

        /**
         * REV-08: the provider accepting the refund is not the money being back. While its refund
         * is still processing the payment stays PAID and the customer sees "refund pending"; the
         * job asks again until the provider says it is done.
         */
        @Test
        void refundStillProcessingAtTheProvider_staysOwed_untilTheProviderSaysDone() {
            CardOrder order = paidOrder(lan);
            fake().setRefundOutcome(RefundOutcome.PENDING);
            try {
                MvcTestResult cancelled = cancel(lan, order.number());

                assertThat(cancelled)
                        .bodyJson()
                        .extractingPath("$.data.refundStatus")
                        .isEqualTo("PENDING");
                assertThat(paymentStatus(order.number())).isEqualTo("PAID");
                assertThat(retryRefunds()).isEqualTo(new RefundRun(0, 1, 0));
                assertThat(attemptStatus(order.ref())).isEqualTo("SUCCEEDED");
            } finally {
                fake().setRefundOutcome(RefundOutcome.DONE);
            }

            assertThat(retryRefunds()).isEqualTo(new RefundRun(1, 0, 0));
            assertThat(paymentStatus(order.number())).isEqualTo("REFUNDED");
            assertThat(attemptStatus(order.ref())).isEqualTo("REFUNDED");
        }

        /**
         * The timer's job runs the same retry under a ShedLock lock. The only test that runs the
         * job itself: ShedLock remembers in memory that the lock row exists, so a second test would
         * find the row deleted by the clean-up and not get the lock.
         */
        @Test
        void theJob_refundsWhatIsOwed_andHoldsALock_soARunRightAfterIsSkipped() {
            CardOrder order = paidOrder(lan);
            fake().failRefunds(true);
            assertThat(cancel(lan, order.number())).hasStatusOk();
            fake().failRefunds(false);

            RefundRun first = refundJob.run();
            RefundRun second = refundJob.run(); // lockAtLeastFor keeps the lock for 10 s

            assertThat(first).isEqualTo(new RefundRun(1, 0, 0));
            assertThat(second).isNull();
            assertThat(paymentStatus(order.number())).isEqualTo("REFUNDED");
            assertThat(
                            jdbc.sql(
                                            "SELECT count(*) FROM common.shedlock WHERE name ="
                                                    + " 'refund-retry'")
                                    .query(Long.class)
                                    .single())
                    .isOne();
        }

        @Test
        void unpaidCardOrder_isCancelled_itsAttemptCanceled_andTheHoldReleased() {
            CardOrder order = cardOrder(lan);
            assertThat(stock()).isEqualTo(STOCK + "|1");

            MvcTestResult cancelled = cancel(lan, order.number());

            assertThat(cancelled).hasStatusOk();
            assertThat(cancelled)
                    .bodyJson()
                    .extractingPath("$.data.refundStatus")
                    .isEqualTo("NONE");
            assertThat(orderStatus(order.number())).isEqualTo("CANCELLED");
            assertThat(attemptStatus(order.ref())).isEqualTo("CANCELED");
            assertThat(paymentStatus(order.number())).isEqualTo("CLOSED");
            assertThat(holdStatus(order.number())).isEqualTo("RELEASED");
            assertThat(stock()).isEqualTo(STOCK + "|0");
            assertThat(movements("RESTOCK")).isZero();
            assertThat(lastNote(order.number())).isEqualTo("cancelled by customer");
            assertThat(fake().status(null, order.ref())).isEqualTo(ProviderPaymentStatus.CANCELED);
            // B-7: an order that ended unpaid gives its pair back to the cart it came from
            assertThat(cartQuantity(lan)).isOne();
        }

        @Test
        void unpaidCardOrder_paidAtTheProvider_isCancelledAsPaid_andRefunded() {
            // the webhook has not come yet: the provider is asked first, the money is not lost
            CardOrder order = cardOrder(lan);
            fake().setStatus(order.ref(), ProviderPaymentStatus.SUCCEEDED);

            MvcTestResult cancelled = cancel(lan, order.number());

            assertThat(cancelled).hasStatusOk();
            assertThat(cancelled)
                    .bodyJson()
                    .extractingPath("$.data.statusHistory[*].status")
                    .asArray()
                    .containsExactly("PENDING_PAYMENT", "PAID", "CANCELLED");
            assertThat(cancelled)
                    .bodyJson()
                    .extractingPath("$.data.refundStatus")
                    .isEqualTo("REFUNDED");
            assertThat(fake().refundsOf(order.ref())).isOne();
            assertThat(stock()).isEqualTo(STOCK + "|0");
            assertThat(movements("COMMIT")).isOne();
            assertThat(movements("RESTOCK")).isOne();
        }

        @Test
        void unpaidCardOrder_processingAtTheProvider_isA503_andNothingChanges() {
            CardOrder order = cardOrder(lan);
            fake().setStatus(order.ref(), ProviderPaymentStatus.PROCESSING);

            MvcTestResult refused = cancel(lan, order.number());

            assertThat(refused).hasStatus(HttpStatus.SERVICE_UNAVAILABLE);
            assertThat(refused)
                    .bodyJson()
                    .extractingPath("$.code")
                    .isEqualTo("PAYMENT_NOT_SETTLED");
            assertThat(orderStatus(order.number())).isEqualTo("PENDING_PAYMENT");
            assertThat(attemptStatus(order.ref())).isEqualTo("OPEN");
            assertThat(paymentStatus(order.number())).isEqualTo("AWAITING");
            assertThat(stock()).isEqualTo(STOCK + "|1");
        }

        @Test
        void orderBeingProcessed_isA409_andKeepsItsUnits() {
            String number = codOrder(lan, 1);
            staffStartsProcessing(number);

            MvcTestResult refused = cancel(lan, number);

            assertThat(refused).hasStatus(HttpStatus.CONFLICT);
            assertThat(refused)
                    .bodyJson()
                    .extractingPath("$.code")
                    .isEqualTo("ORDER_INVALID_TRANSITION");
            assertThat(orderStatus(number)).isEqualTo("PROCESSING");
            assertThat(stock()).isEqualTo((STOCK - 1) + "|0");
        }

        @Test
        void cancelledAlready_isA409_andNothingComesBackTwice() {
            CardOrder order = paidOrder(lan);
            assertThat(cancel(lan, order.number())).hasStatusOk();

            MvcTestResult again = cancel(lan, order.number());

            assertThat(again).hasStatus(HttpStatus.CONFLICT);
            assertThat(again)
                    .bodyJson()
                    .extractingPath("$.code")
                    .isEqualTo("ORDER_INVALID_TRANSITION");
            assertThat(stock()).isEqualTo(STOCK + "|0");
            assertThat(movements("RESTOCK")).isOne();
            assertThat(fake().refundsOf(order.ref())).isOne();
        }

        @Test
        void somebodyElsesOrder_isNotFound_andAnonymousIsUnauthorized() {
            String number = codOrder(lan, 1);

            MvcTestResult byBinh = cancel(UUID.randomUUID(), number);
            MvcTestResult anonymous = mvc.post().uri(ORDERS + number + "/cancel").exchange();

            assertThat(byBinh).hasStatus(HttpStatus.NOT_FOUND);
            assertThat(byBinh).bodyJson().extractingPath("$.code").isEqualTo("ORDER_NOT_FOUND");
            assertThat(anonymous).hasStatus(HttpStatus.UNAUTHORIZED);
            assertThat(orderStatus(number)).isEqualTo("CONFIRMED_COD");
            assertThat(stock()).isEqualTo((STOCK - 1) + "|0");
        }
    }

    @Nested
    class Races {

        /** Double click, two tabs: one cancellation, one restock, one refund. */
        @RepeatedTest(3)
        void sameOrderCancelledManyTimesAtOnce_isCancelledOnce() throws Exception {
            CardOrder order = paidOrder(lan);
            int clicks = 8;

            List<Integer> answers =
                    atOnce(clicks, i -> cancel(lan, order.number()).getResponse().getStatus());

            assertThat(answers).filteredOn(s -> s == 200).hasSize(1);
            assertThat(answers).filteredOn(s -> s == 409).hasSize(clicks - 1);
            assertThat(orderStatus(order.number())).isEqualTo("CANCELLED");
            assertThat(stock()).isEqualTo(STOCK + "|0");
            assertThat(movements("RESTOCK")).isOne();
            assertThat(fake().refundsOf(order.ref())).isOne();
            assertThat(paymentStatus(order.number())).isEqualTo("REFUNDED");
        }

        /**
         * The member cancels while a staff member's "start processing" holds the order row: the
         * member waits on the row, then loses (409), and nothing comes back to stock.
         * Deterministic: the staff transaction commits only once the member's is seen waiting on
         * its lock.
         */
        @Test
        void staffHoldsTheOrder_memberCancelsMeanwhile_staffWins_stockUntouched() throws Exception {
            String number = codOrder(lan, 1);
            CountDownLatch staffSaved = new CountDownLatch(1);
            CountDownLatch memberWaiting = new CountDownLatch(1);
            try (ExecutorService pool = Executors.newVirtualThreadPerTaskExecutor()) {
                Future<?> staff =
                        pool.submit(
                                () ->
                                        transactions.executeWithoutResult(
                                                tx -> {
                                                    Order order = load(number);
                                                    order.startProcessing(STAFF, Instant.now());
                                                    orders.save(order); // flush: row locked
                                                    staffSaved.countDown();
                                                    await(memberWaiting);
                                                }));
                await(staffSaved);
                Future<Integer> member =
                        pool.submit(() -> cancel(lan, number).getResponse().getStatus());
                waitUntilSomebodyWaitsOnALock();
                memberWaiting.countDown();

                staff.get(30, TimeUnit.SECONDS);
                assertThat(member.get(30, TimeUnit.SECONDS)).isEqualTo(409);
            }
            assertThat(orderStatus(number)).isEqualTo("PROCESSING");
            assertThat(stock()).isEqualTo((STOCK - 1) + "|0");
            assertThat(movements("RESTOCK")).isZero();
        }

        /**
         * REV-06, REV-07: the member cancels a waiting order in one tab while a checkout in another
         * tab holds the same stock rows and then writes the member's cart. Both take stock first
         * and the cart row last, so the cancel waits instead of deadlocking (PostgreSQL would kill
         * one of them: a 500). Deterministic: the checkout writes the cart only once the cancel is
         * seen waiting on a lock.
         */
        @Test
        void cancelWhileACheckoutHoldsTheStock_waits_doesNotDeadlock() throws Exception {
            String number = unpaidOrder(lan);
            try (ExecutorService pool = Executors.newVirtualThreadPerTaskExecutor()) {
                Future<Integer> member =
                        transactions.execute(
                                tx -> {
                                    // a checkout's order of locks: stock rows, …, then the cart
                                    lockStock.lock(List.of(sku));
                                    Future<Integer> cancelling =
                                            pool.submit(
                                                    () ->
                                                            cancel(lan, number)
                                                                    .getResponse()
                                                                    .getStatus());
                                    waitUntilSomebodyWaitsOnALock();
                                    jdbc.sql(
                                                    "UPDATE cart.cart SET updated_at = now()"
                                                            + " WHERE customer_id = ?")
                                            .param(lan)
                                            .update();
                                    return cancelling;
                                });

                assertThat(member.get(30, TimeUnit.SECONDS)).isEqualTo(200);
            }
            assertThat(orderStatus(number)).isEqualTo("CANCELLED");
            assertThat(paymentStatus(number)).isEqualTo("CLOSED");
            assertThat(stock()).isEqualTo(STOCK + "|0");
            assertThat(movements("RELEASE")).isOne();
            assertThat(cartQuantity(lan)).isOne();
        }

        /** Either one may win; whichever does, the other is refused and stock adds up. */
        @RepeatedTest(5)
        void memberAndStaffAtTheSameInstant_oneWins_andStockAddsUp() throws Exception {
            String number = codOrder(lan, 1);

            List<String> outcomes =
                    atOnce(
                            2,
                            i -> {
                                if (i == 0) {
                                    int status = cancel(lan, number).getResponse().getStatus();
                                    return status == 200 ? "cancelled" : "member lost " + status;
                                }
                                try {
                                    transactions.executeWithoutResult(
                                            tx -> {
                                                Order order = load(number);
                                                order.startProcessing(STAFF, Instant.now());
                                                orders.save(order);
                                            });
                                    return "processing";
                                } catch (OptimisticLockingFailureException
                                        | ResourceConflictException e) {
                                    return "staff lost";
                                }
                            });

            if (orderStatus(number).equals("CANCELLED")) {
                assertThat(outcomes).containsExactlyInAnyOrder("cancelled", "staff lost");
                assertThat(stock()).isEqualTo(STOCK + "|0");
                assertThat(movements("RESTOCK")).isOne();
            } else {
                assertThat(orderStatus(number)).isEqualTo("PROCESSING");
                assertThat(outcomes).containsExactlyInAnyOrder("processing", "member lost 409");
                assertThat(stock()).isEqualTo((STOCK - 1) + "|0");
                assertThat(movements("RESTOCK")).isZero();
            }
        }

        /** Retro M3, REV-03: more successful writes at once than the pool has connections. */
        @Test
        void moreCancellationsThanPooledConnections_allSucceed() throws Exception {
            int customers = 5 * hikari.getMaximumPoolSize();
            List<UUID> accounts = new ArrayList<>();
            List<String> numbers = new ArrayList<>();
            List<String> refs = new ArrayList<>();
            for (int i = 0; i < customers; i++) {
                UUID account = UUID.randomUUID();
                accounts.add(account);
                if (i % 2 == 0) {
                    numbers.add(codOrder(account, 1));
                    refs.add(null);
                } else {
                    CardOrder paid = paidOrder(account);
                    numbers.add(paid.number());
                    refs.add(paid.ref());
                }
            }
            assertThat(stock()).isEqualTo((STOCK - customers) + "|0");

            List<String> outcomes =
                    atOnce(
                            customers,
                            i ->
                                    cancelOrder
                                            .cancel(numbers.get(i), accounts.get(i))
                                            .status()
                                            .name());

            assertThat(outcomes).hasSize(customers).containsOnly("CANCELLED");
            assertThat(stock()).isEqualTo(STOCK + "|0");
            assertThat(movements("RESTOCK")).isEqualTo(customers);
            assertThat(refs.stream().filter(r -> r != null).map(fake()::refundsOf)).containsOnly(1);
            assertThat(
                            jdbc.sql(
                                            "SELECT count(*) FROM payment.payment WHERE status ="
                                                    + " 'REFUNDED'")
                                    .query(Long.class)
                                    .single())
                    .isEqualTo(customers / 2);
        }
    }

    /**
     * Một lượt job sau khi mọi lịch hẹn đã tới (PAY-01): test không đợi được 1 phút thật, nên đưa
     * hẹn về quá khứ. Việc lùi dần được thử riêng ở {@code RefundBackoffIT}.
     */
    private RefundRun retryRefunds() {
        jdbc.sql(
                        "UPDATE payment.payment SET refund_retry_after = now() - interval '1"
                                + " second' WHERE refund_retry_after IS NOT NULL")
                .update();
        return retryPendingRefunds.retryPending(50);
    }

    // ---- placing orders ----

    private record CardOrder(String number, String ref) {}

    private String codOrder(UUID account, int quantity) {
        asyncTasks.awaitIdle(); // the previous order empties the cart after its response
        UUID cart =
                addToCart
                        .execute(new AddCartItemCommand(CartOwner.customer(account), sku, quantity))
                        .id();
        return placeOrder.place(command(account, cart, PaymentMethod.COD, quantity)).orderNumber();
    }

    /** Card order waiting for money; the customer has not opened the payment step. */
    private String unpaidOrder(UUID account) {
        asyncTasks.awaitIdle();
        UUID cart =
                addToCart.execute(new AddCartItemCommand(CartOwner.customer(account), sku, 1)).id();
        return placeOrder.place(command(account, cart, PaymentMethod.CARD, 1)).orderNumber();
    }

    /** Card order waiting for money, with an open attempt at the fake provider. */
    private CardOrder cardOrder(UUID account) {
        String number = unpaidOrder(account);
        String ref = startCardPayment.start(number, OrderViewer.customer(account)).providerRef();
        return new CardOrder(number, ref);
    }

    /** Card order paid, as the provider's webhook confirms it (ORD-06). */
    private CardOrder paidOrder(UUID account) {
        CardOrder order = cardOrder(account);
        providerEvents.handle(
                new ProviderEventCommand(
                        "evt_" + UUID.randomUUID(),
                        "payment_intent.succeeded",
                        ProviderEventCommand.Kind.SUCCEEDED,
                        order.ref(),
                        null));
        assertThat(orderStatus(order.number())).isEqualTo("PAID");
        return order;
    }

    /** Members get free delivery (FR-CHK-10): the total they saw is just the pairs (BD-12). */
    private PlaceOrderCommand command(UUID account, UUID cart, PaymentMethod method, int pairs) {
        return new PlaceOrderCommand(
                account,
                cart,
                new Email("lan@example.com"),
                new ShippingAddress(
                        "Tran Thi Lan", "0900000000", "1 Duong ABC", null, null, null, "Ha Noi"),
                ShippingMethod.STANDARD,
                method,
                Money.ofMinor(900_000L * pairs, java.util.Currency.getInstance("VND")),
                jdbc.sql("SELECT version FROM cart.cart WHERE id = ?")
                        .param(cart)
                        .query(Long.class)
                        .single());
    }

    /** Units of the shoe in the account's cart. */
    private long cartQuantity(UUID account) {
        return jdbc.sql(
                        "SELECT coalesce(sum(l.quantity), 0) FROM cart.cart_line l"
                                + " JOIN cart.cart c ON c.id = l.cart_id WHERE c.customer_id = ?")
                .param(account)
                .query(Long.class)
                .single();
    }

    private void staffStartsProcessing(String number) {
        transactions.executeWithoutResult(
                tx -> {
                    Order order = load(number);
                    order.startProcessing(STAFF, Instant.now());
                    orders.save(order);
                });
    }

    private Order load(String number) {
        return orders.findByNumber(OrderNumber.parse(number)).orElseThrow();
    }

    // ---- HTTP ----

    private MvcTestResult cancel(UUID account, String number) {
        return mvc.post()
                .uri(ORDERS + number + "/cancel")
                .header("Authorization", "Bearer " + token(account))
                .exchange();
    }

    private MvcTestResult get(UUID account, String number) {
        return mvc.get()
                .uri(ORDERS + number)
                .header("Authorization", "Bearer " + token(account))
                .exchange();
    }

    private String token(UUID account) {
        Instant now = Instant.now();
        return encoder.encode(
                        JwtEncoderParameters.from(
                                JwtClaimsSet.builder()
                                        .issuer("strideshop")
                                        .subject(account.toString())
                                        .claim("roles", List.of("CUSTOMER"))
                                        .issuedAt(now)
                                        .expiresAt(now.plusSeconds(900))
                                        .build()))
                .getTokenValue();
    }

    // ---- concurrency ----

    private interface Task<T> {
        T run(int index) throws Exception;
    }

    /** Every task starts at the same instant on its own virtual thread. */
    private static <T> List<T> atOnce(int count, Task<T> task) throws Exception {
        CountDownLatch go = new CountDownLatch(1);
        List<Future<T>> futures = new ArrayList<>();
        try (ExecutorService pool = Executors.newVirtualThreadPerTaskExecutor()) {
            for (int i = 0; i < count; i++) {
                int index = i;
                futures.add(
                        pool.submit(
                                () -> {
                                    go.await();
                                    return task.run(index);
                                }));
            }
            go.countDown();
        }
        List<T> results = new ArrayList<>();
        for (Future<T> future : futures) {
            results.add(future.get(60, TimeUnit.SECONDS));
        }
        return results;
    }

    private static void await(CountDownLatch latch) {
        try {
            assertThat(latch.await(30, TimeUnit.SECONDS)).isTrue();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(e);
        }
    }

    /** Polls PostgreSQL until a session waits on a row lock. */
    private void waitUntilSomebodyWaitsOnALock() {
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(30);
        while (System.nanoTime() < deadline) {
            long waiting =
                    jdbc.sql(
                                    "SELECT count(*) FROM pg_stat_activity WHERE wait_event_type ="
                                            + " 'Lock' AND datname = current_database()")
                            .query(Long.class)
                            .single();
            if (waiting > 0) {
                return;
            }
            LockSupport.parkNanos(TimeUnit.MILLISECONDS.toNanos(20));
        }
        throw new AssertionError("nobody waited on a lock");
    }

    // ---- reading the database ----

    private FakePaymentProvider fake() {
        return (FakePaymentProvider) provider;
    }

    /** Counted after commit through the outbox (SalesCountConsumer). */
    private int soldCount() {
        asyncTasks.awaitIdle();
        return jdbc.sql("SELECT sold_count FROM catalog.colorway WHERE code = 'EVO1'")
                .query(Integer.class)
                .single();
    }

    private String orderStatus(String number) {
        return jdbc.sql("SELECT status FROM ordering.orders WHERE order_number = ?")
                .param(number)
                .query(String.class)
                .single();
    }

    private String paymentStatus(String number) {
        return jdbc.sql("SELECT status FROM payment.payment WHERE order_number = ?")
                .param(number)
                .query(String.class)
                .single();
    }

    private String attemptStatus(String ref) {
        return jdbc.sql("SELECT status FROM payment.payment_attempt WHERE provider_ref = ?")
                .param(ref)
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

    private String lastNote(String number) {
        return jdbc.sql(
                        "SELECT h.note FROM ordering.order_status_history h JOIN ordering.orders"
                                + " o ON o.id = h.order_id WHERE o.order_number = ? ORDER BY"
                                + " h.position DESC LIMIT 1")
                .param(number)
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
}
