package com.strideshop.ordering.infrastructure.restapi;

import static org.assertj.core.api.Assertions.assertThat;

import java.sql.Timestamp;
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

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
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
import com.strideshop.common.domain.model.Email;
import com.strideshop.common.domain.model.Money;
import com.strideshop.inventory.domain.model.StockItem;
import com.strideshop.inventory.infrastructure.adapter.StockItemPersistenceAdapter;
import com.strideshop.ordering.application.dto.OrderViewer;
import com.strideshop.ordering.application.dto.PlaceOrderCommand;
import com.strideshop.ordering.application.port.driven.OrderRepositoryPort;
import com.strideshop.ordering.application.port.driving.PlaceOrderUseCase;
import com.strideshop.ordering.application.port.driving.StartCardPaymentUseCase;
import com.strideshop.ordering.domain.model.Order;
import com.strideshop.ordering.domain.model.OrderNumber;
import com.strideshop.ordering.domain.model.PaymentMethod;
import com.strideshop.ordering.domain.model.ShippingAddress;
import com.strideshop.ordering.domain.model.ShippingMethod;
import com.strideshop.payment.application.dto.ProviderEventCommand;
import com.strideshop.payment.application.port.driven.PaymentProviderPort;
import com.strideshop.payment.application.port.driving.HandleProviderEventUseCase;
import com.strideshop.payment.infrastructure.adapter.FakePaymentProvider;
import com.strideshop.support.AsyncTasks;
import com.strideshop.support.IntegrationTest;

/**
 * ORD-10 acceptance on PostgreSQL (FR-ORD-09, BD-17): staff take an order to {@code DELIVERED}, or
 * cancel it while packing or once it is back from a failed delivery; units come back once, money
 * once; two staff at once → one 409; customers and guests are kept out. Not {@code @Transactional}:
 * every step commits as in production; {@link #cleanUp()} deletes it.
 */
@IntegrationTest
class AdminOrderIT {

    private static final String ADMIN_ORDERS = "/api/v1/admin/orders";
    private static final int STOCK = 100;

    @Autowired MockMvcTester mvc;
    @Autowired JwtEncoder encoder;
    @Autowired CategoryPersistenceAdapter categories;
    @Autowired ProductPersistenceAdapter products;
    @Autowired StockItemPersistenceAdapter stockItems;
    @Autowired AddCartItemUseCase addToCart;
    @Autowired PlaceOrderUseCase placeOrder;
    @Autowired StartCardPaymentUseCase startCardPayment;
    @Autowired HandleProviderEventUseCase providerEvents;
    @Autowired OrderRepositoryPort orders;
    @Autowired PaymentProviderPort provider;
    @Autowired TransactionTemplate transactions;
    @Autowired JdbcClient jdbc;
    @Autowired AsyncTasks asyncTasks;

    private final UUID staff = UUID.randomUUID();
    private final UUID otherStaff = UUID.randomUUID();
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
        asyncTasks.awaitIdle();
        for (String table :
                new String[] {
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
    class Transitions {

        @Test
        void codOrder_goesAllTheWayToDelivered_andEveryStepNamesTheStaff() {
            String number = codOrder(lan, 2);

            assertThat(transition(staff, number, "{\"to\":\"PROCESSING\"}")).hasStatusOk();
            assertThat(transition(staff, number, "{\"to\":\"SHIPPED\",\"trackingNo\":\" VN42 \"}"))
                    .hasStatusOk();
            MvcTestResult delivered = transition(otherStaff, number, "{\"to\":\"DELIVERED\"}");

            assertThat(delivered).hasStatusOk();
            var json = assertThat(delivered).bodyJson();
            json.extractingPath("$.data.status").isEqualTo("DELIVERED");
            json.extractingPath("$.data.statusHistory[*].status")
                    .asArray()
                    .containsExactly(
                            "PENDING_PAYMENT",
                            "CONFIRMED_COD",
                            "PROCESSING",
                            "SHIPPED",
                            "DELIVERED");
            assertThat(changedBy(number))
                    .containsExactly(
                            lan.toString(),
                            lan.toString(),
                            staff.toString(),
                            staff.toString(),
                            otherStaff.toString());
            assertThat(
                            jdbc.sql(
                                            "SELECT tracking_no FROM ordering.orders WHERE"
                                                    + " order_number = ?")
                                    .param(number)
                                    .query(String.class)
                                    .single())
                    .isEqualTo("VN42");
            assertThat(stock()).isEqualTo((STOCK - 2) + "|0");
            assertThat(movements("RESTOCK")).isZero();
        }

        @Test
        void paidOrderBeingPacked_isCancelled_unitsComeBack_andTheMoney() {
            CardOrder order = paidOrder(lan);
            assertThat(transition(staff, order.number(), "{\"to\":\"PROCESSING\"}")).hasStatusOk();

            MvcTestResult cancelled =
                    transition(
                            staff,
                            order.number(),
                            "{\"from\":\"PROCESSING\",\"to\":\"CANCELLED\",\"reason\":\"damaged in"
                                    + " stock\"}");

            assertThat(cancelled).hasStatusOk();
            var json = assertThat(cancelled).bodyJson();
            json.extractingPath("$.data.status").isEqualTo("CANCELLED");
            json.extractingPath("$.data.refundStatus").isEqualTo("REFUNDED");
            assertThat(fake().refundsOf(order.ref())).isOne();
            assertThat(paymentStatus(order.number())).isEqualTo("REFUNDED");
            assertThat(stock()).isEqualTo(STOCK + "|0");
            assertThat(movements("RESTOCK")).isOne();
            assertThat(lastNote(order.number())).isEqualTo("damaged in stock");
            assertThat(changedBy(order.number()).getLast()).isEqualTo(staff.toString());
            // the member sees the same order
            assertThat(get(lan, order.number()))
                    .bodyJson()
                    .extractingPath("$.data.refundStatus")
                    .isEqualTo("REFUNDED");
        }

        /** BD-17: cancelling a shipped order is the staff saying the parcel is back in stock. */
        @Test
        void shippedCodOrder_backFromAFailedDelivery_isCancelled_unitsBack_nothingToRefund() {
            String number = codOrder(lan, 1);
            transition(staff, number, "{\"to\":\"PROCESSING\"}");
            transition(staff, number, "{\"to\":\"SHIPPED\",\"trackingNo\":\"VN1\"}");
            assertThat(stock()).isEqualTo((STOCK - 1) + "|0");

            MvcTestResult cancelled =
                    transition(
                            staff,
                            number,
                            "{\"from\":\"SHIPPED\",\"to\":\"CANCELLED\",\"reason\":\"nobody home,"
                                    + " parcel back\"}");

            assertThat(cancelled).hasStatusOk();
            assertThat(cancelled)
                    .bodyJson()
                    .extractingPath("$.data.refundStatus")
                    .isEqualTo("NONE");
            assertThat(stock()).isEqualTo(STOCK + "|0");
            assertThat(holdStatus(number)).isEqualTo("RETURNED");
        }

        @Test
        void orderWaitingForMoney_isA409_andKeepsItsHold() {
            CardOrder order = cardOrder(lan);

            MvcTestResult refused =
                    transition(
                            staff,
                            order.number(),
                            "{\"from\":\"PENDING_PAYMENT\",\"to\":\"CANCELLED\",\"reason\":\"x\"}");

            assertThat(refused).hasStatus(HttpStatus.CONFLICT);
            assertThat(refused)
                    .bodyJson()
                    .extractingPath("$.code")
                    .isEqualTo("ORDER_INVALID_TRANSITION");
            assertThat(orderStatus(order.number())).isEqualTo("PENDING_PAYMENT");
            assertThat(stock()).isEqualTo(STOCK + "|1");
        }

        @Test
        void skippingAStep_isA409() {
            String number = codOrder(lan, 1);

            MvcTestResult refused =
                    transition(staff, number, "{\"to\":\"SHIPPED\",\"trackingNo\":\"VN1\"}");

            assertThat(refused).hasStatus(HttpStatus.CONFLICT);
            assertThat(refused)
                    .bodyJson()
                    .extractingPath("$.code")
                    .isEqualTo("ORDER_INVALID_TRANSITION");
            assertThat(orderStatus(number)).isEqualTo("CONFIRMED_COD");
        }

        @ParameterizedTest
        @ValueSource(
                strings = {
                    "{\"to\":\"SHIPPED\"}",
                    "{\"to\":\"SHIPPED\",\"trackingNo\":\"  \"}",
                    "{\"to\":\"CANCELLED\",\"from\":\"PROCESSING\"}",
                    "{\"to\":\"CANCELLED\",\"reason\":\"x\"}",
                    "{\"to\":\"PAID\"}",
                    "{}"
                })
        void incompleteRequest_isA400_andChangesNothing(String body) {
            String number = codOrder(lan, 1);
            transition(staff, number, "{\"to\":\"PROCESSING\"}");

            MvcTestResult refused = transition(staff, number, body);

            assertThat(refused).hasStatus(HttpStatus.BAD_REQUEST);
            assertThat(refused).bodyJson().extractingPath("$.code").isEqualTo("VALIDATION_FAILED");
            assertThat(orderStatus(number)).isEqualTo("PROCESSING");
        }

        /**
         * The screen still says PROCESSING ("the units go back to stock") while a colleague has
         * just handed the parcel over: cancelling now would put units on the shelf that are on a
         * truck (BD-17).
         */
        @Test
        void cancellingFromAnOutdatedScreen_isA409_andStockStaysPut() {
            String number = codOrder(lan, 1);
            transition(staff, number, "{\"to\":\"PROCESSING\"}");
            transition(otherStaff, number, "{\"to\":\"SHIPPED\",\"trackingNo\":\"VN1\"}");

            MvcTestResult refused =
                    transition(
                            staff,
                            number,
                            "{\"from\":\"PROCESSING\",\"to\":\"CANCELLED\",\"reason\":\"x\"}");

            assertThat(refused).hasStatus(HttpStatus.CONFLICT);
            assertThat(refused)
                    .bodyJson()
                    .extractingPath("$.code")
                    .isEqualTo("CONCURRENT_MODIFICATION");
            assertThat(orderStatus(number)).isEqualTo("SHIPPED");
            assertThat(stock()).isEqualTo((STOCK - 1) + "|0");
        }

        @Test
        void unknownOrder_isA404() {
            assertThat(transition(staff, "SS-2026-999999", "{\"to\":\"PROCESSING\"}"))
                    .hasStatus(HttpStatus.NOT_FOUND);
        }

        @Test
        void customersAndGuests_areKeptOut() {
            String number = codOrder(lan, 1);

            assertThat(
                            mvc.post()
                                    .uri(ADMIN_ORDERS + "/" + number + "/transitions")
                                    .header("Authorization", "Bearer " + token(lan, "CUSTOMER"))
                                    .contentType(MediaType.APPLICATION_JSON)
                                    .content("{\"to\":\"PROCESSING\"}")
                                    .exchange())
                    .hasStatus(HttpStatus.FORBIDDEN);
            assertThat(
                            mvc.post()
                                    .uri(ADMIN_ORDERS + "/" + number + "/transitions")
                                    .contentType(MediaType.APPLICATION_JSON)
                                    .content("{\"to\":\"PROCESSING\"}")
                                    .exchange())
                    .hasStatus(HttpStatus.UNAUTHORIZED);
            assertThat(
                            mvc.get()
                                    .uri(ADMIN_ORDERS)
                                    .header("Authorization", "Bearer " + token(lan, "CUSTOMER"))
                                    .exchange())
                    .hasStatus(HttpStatus.FORBIDDEN);
            assertThat(orderStatus(number)).isEqualTo("CONFIRMED_COD");
        }
    }

    @Nested
    class Races {

        /** Either may win; the other is refused, and the order moved exactly once. */
        @RepeatedTest(3)
        void twoStaffAtOnce_oneWins_theOtherGetsA409() throws Exception {
            String number = codOrder(lan, 1);
            List<UUID> who = List.of(staff, otherStaff);

            List<Integer> answers =
                    atOnce(
                            2,
                            i ->
                                    transition(who.get(i), number, "{\"to\":\"PROCESSING\"}")
                                            .getResponse()
                                            .getStatus());

            assertThat(answers).containsExactlyInAnyOrder(200, 409);
            assertThat(orderStatus(number)).isEqualTo("PROCESSING");
            assertThat(changedBy(number)).hasSize(3);
        }

        /**
         * One staff member's change holds the order row; the other's cancel waits on it, then finds
         * the version moved: 409, nothing written, no unit back in stock. Deterministic: the first
         * transaction commits only once the second is seen waiting on its lock.
         */
        @Test
        void staffHoldsTheOrder_anotherStaffCancelsMeanwhile_waitsThenLoses() throws Exception {
            String number = codOrder(lan, 1);
            CountDownLatch firstSaved = new CountDownLatch(1);
            CountDownLatch secondWaiting = new CountDownLatch(1);
            try (ExecutorService pool = Executors.newVirtualThreadPerTaskExecutor()) {
                Future<?> first =
                        pool.submit(
                                () ->
                                        transactions.executeWithoutResult(
                                                tx -> {
                                                    Order order = load(number);
                                                    order.startProcessing(staff, Instant.now());
                                                    orders.save(order); // flush: row locked
                                                    firstSaved.countDown();
                                                    await(secondWaiting);
                                                }));
                await(firstSaved);
                Future<MvcTestResult> second =
                        pool.submit(
                                () ->
                                        transition(
                                                otherStaff,
                                                number,
                                                "{\"from\":\"CONFIRMED_COD\",\"to\":\"CANCELLED\",\"reason\":\"x\"}"));
                waitUntilSomebodyWaitsOnALock();
                secondWaiting.countDown();

                first.get(30, TimeUnit.SECONDS);
                MvcTestResult lost = second.get(30, TimeUnit.SECONDS);
                assertThat(lost).hasStatus(HttpStatus.CONFLICT);
                assertThat(lost)
                        .bodyJson()
                        .extractingPath("$.code")
                        .isEqualTo("CONCURRENT_MODIFICATION");
            }
            assertThat(orderStatus(number)).isEqualTo("PROCESSING");
            assertThat(stock()).isEqualTo((STOCK - 1) + "|0");
            assertThat(movements("RESTOCK")).isZero();
        }
    }

    @Nested
    class Detail {

        @Test
        void showsWhatTheCustomerSees_plusTrackingNotesAndNextSteps() {
            String number = codOrder(lan, 2);
            transition(staff, number, "{\"to\":\"PROCESSING\"}");
            transition(staff, number, "{\"to\":\"SHIPPED\",\"trackingNo\":\"VN42\"}");

            MvcTestResult opened = detail(staff, "STAFF", number);

            assertThat(opened).hasStatusOk();
            assertThat(opened).headers().hasValue("Cache-Control", "no-store");
            var json = assertThat(opened).bodyJson();
            json.extractingPath("$.data.order.orderNumber").isEqualTo(number);
            json.extractingPath("$.data.order.shippingAddress.phone").isEqualTo("0900000000");
            json.extractingPath("$.data.trackingNo").isEqualTo("VN42");
            json.extractingPath("$.data.nextSteps")
                    .asArray()
                    .containsExactly("DELIVERED", "CANCELLED");
            json.extractingPath("$.data.history[*].byStaff")
                    .asArray()
                    .containsExactly(false, false, true, true);
        }

        @Test
        void cancelledOrder_tellsWhy_andThatTheMoneyWentBack() {
            CardOrder order = paidOrder(lan);
            transition(
                    staff,
                    order.number(),
                    "{\"from\":\"PAID\",\"to\":\"CANCELLED\",\"reason\":\"damaged in stock\"}");

            var json = assertThat(detail(staff, "ADMIN", order.number())).bodyJson();

            json.extractingPath("$.data.order.refundStatus").isEqualTo("REFUNDED");
            json.extractingPath("$.data.history[2].note").isEqualTo("damaged in stock");
            json.extractingPath("$.data.history[2].byStaff").isEqualTo(true);
            json.extractingPath("$.data.trackingNo").isEqualTo("");
            json.extractingPath("$.data.nextSteps").asArray().isEmpty();
        }

        @Test
        void unknownOrMalformedNumber_isA404_andCustomersAreKeptOut() {
            String number = codOrder(lan, 1);

            for (String missing : List.of("SS-2026-999999", "nonsense")) {
                MvcTestResult refused = detail(staff, "STAFF", missing);
                assertThat(refused).hasStatus(HttpStatus.NOT_FOUND);
                assertThat(refused)
                        .bodyJson()
                        .extractingPath("$.code")
                        .isEqualTo("ORDER_NOT_FOUND");
            }
            // even their own order: the notes are internal
            assertThat(detail(lan, "CUSTOMER", number)).hasStatus(HttpStatus.FORBIDDEN);
        }

        private MvcTestResult detail(UUID account, String role, String number) {
            return mvc.get()
                    .uri(ADMIN_ORDERS + "/" + number)
                    .header("Authorization", "Bearer " + token(account, role))
                    .exchange();
        }
    }

    @Nested
    class Listing {

        @Test
        void newestFirst_withWhatStaffNeedToKnow() {
            String older = codOrder(lan, 2);
            String newer = codOrder(UUID.randomUUID(), 1);
            placedAt(older, "2026-12-16T01:00:00Z");
            placedAt(newer, "2026-12-16T02:00:00Z");

            MvcTestResult listed = list("");

            assertThat(listed).hasStatusOk();
            var json = assertThat(listed).bodyJson();
            json.extractingPath("$.totalElements").isEqualTo(2);
            json.extractingPath("$.content[*].orderNumber").asArray().containsExactly(newer, older);
            json.extractingPath("$.content[1].status").isEqualTo("CONFIRMED_COD");
            json.extractingPath("$.content[1].paymentMethod").isEqualTo("COD");
            json.extractingPath("$.content[1].email").isEqualTo("lan@example.com");
            json.extractingPath("$.content[1].recipientName").isEqualTo("Tran Thi Lan");
            json.extractingPath("$.content[1].totalQuantity").isEqualTo(2);
        }

        @Test
        void filtersByStatus() {
            String waiting = codOrder(lan, 1);
            String packing = codOrder(UUID.randomUUID(), 1);
            transition(staff, packing, "{\"to\":\"PROCESSING\"}");

            assertThat(list("?status=PROCESSING"))
                    .bodyJson()
                    .extractingPath("$.content[*].orderNumber")
                    .asArray()
                    .containsExactly(packing);
            assertThat(list("?status=CONFIRMED_COD"))
                    .bodyJson()
                    .extractingPath("$.content[*].orderNumber")
                    .asArray()
                    .containsExactly(waiting);
        }

        /** 17:30 UTC on the 15th is 00:30 on the 16th in Vietnam: it belongs to the 16th. */
        @Test
        void filtersByDay_inTheShopsTimeZone_bothEndsIncluded() {
            String late15 = codOrder(lan, 1);
            String early16 = codOrder(UUID.randomUUID(), 1);
            String late16 = codOrder(UUID.randomUUID(), 1);
            placedAt(late15, "2026-12-15T16:59:59Z"); // 23:59:59 on the 15th in Vietnam
            placedAt(early16, "2026-12-15T17:30:00Z"); // 00:30 on the 16th
            placedAt(late16, "2026-12-16T16:59:59Z"); // 23:59:59 on the 16th

            assertThat(list("?from=2026-12-16&to=2026-12-16"))
                    .bodyJson()
                    .extractingPath("$.content[*].orderNumber")
                    .asArray()
                    .containsExactly(late16, early16);
            assertThat(list("?to=2026-12-15"))
                    .bodyJson()
                    .extractingPath("$.content[*].orderNumber")
                    .asArray()
                    .containsExactly(late15);
            assertThat(list("?from=2026-12-17"))
                    .bodyJson()
                    .extractingPath("$.totalElements")
                    .isEqualTo(0);
        }

        /** REV-07 U-6: the customer reads one thing over the phone; staff finds that order. */
        @Test
        void findsTheOrder_byItsNumber_email_orPhone_exactly() {
            String calling = codOrder(lan, 1);
            String other = codOrder(UUID.randomUUID(), 1);
            jdbc.sql(
                            "UPDATE ordering.orders SET email = 'mai@example.com',"
                                    + " ship_phone = '0912345678' WHERE order_number = ?")
                    .param(calling)
                    .update();

            for (String q :
                    List.of(
                            calling.toLowerCase(),
                            "Mai@Example.com",
                            "+84 912 345 678",
                            "0912345678")) {
                assertThat(search(q))
                        .bodyJson()
                        .extractingPath("$.content[*].orderNumber")
                        .asArray()
                        .as(q)
                        .containsExactly(calling);
            }
            assertThat(search("Tran")).bodyJson().extractingPath("$.totalElements").isEqualTo(0);
            assertThat(list("?q=" + other + "&status=PROCESSING"))
                    .bodyJson()
                    .extractingPath("$.totalElements")
                    .isEqualTo(0);
        }

        @Test
        void pages_countFromOne() {
            List<String> numbers = new ArrayList<>();
            for (int i = 0; i < 3; i++) {
                numbers.add(codOrder(UUID.randomUUID(), 1));
                placedAt(numbers.getLast(), "2026-12-16T0" + i + ":00:00Z");
            }

            var json = assertThat(list("?page=2&pageSize=2")).bodyJson();

            json.extractingPath("$.number").isEqualTo(2);
            json.extractingPath("$.totalPages").isEqualTo(2);
            json.extractingPath("$.content[*].orderNumber")
                    .asArray()
                    .containsExactly(numbers.getFirst());
        }

        @Test
        void badFilter_isA400() {
            assertThat(list("?status=SOMETHING")).hasStatus(HttpStatus.BAD_REQUEST);
            assertThat(list("?from=16-12-2026")).hasStatus(HttpStatus.BAD_REQUEST);
        }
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

    private CardOrder cardOrder(UUID account) {
        asyncTasks.awaitIdle();
        UUID cart =
                addToCart.execute(new AddCartItemCommand(CartOwner.customer(account), sku, 1)).id();
        String number =
                placeOrder.place(command(account, cart, PaymentMethod.CARD, 1)).orderNumber();
        String ref = startCardPayment.start(number, OrderViewer.customer(account)).providerRef();
        return new CardOrder(number, ref);
    }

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

    private Order load(String number) {
        return orders.findByNumber(OrderNumber.parse(number)).orElseThrow();
    }

    private void placedAt(String number, String instant) {
        jdbc.sql("UPDATE ordering.orders SET placed_at = ? WHERE order_number = ?")
                .params(Timestamp.from(Instant.parse(instant)), number)
                .update();
    }

    // ---- HTTP ----

    private MvcTestResult transition(UUID account, String number, String body) {
        return mvc.post()
                .uri(ADMIN_ORDERS + "/" + number + "/transitions")
                .header("Authorization", "Bearer " + token(account, "STAFF"))
                .contentType(MediaType.APPLICATION_JSON)
                .content(body)
                .exchange();
    }

    private MvcTestResult search(String q) {
        return mvc.get()
                .uri(ADMIN_ORDERS)
                .param("q", q)
                .header("Authorization", "Bearer " + token(staff, "STAFF"))
                .exchange();
    }

    private MvcTestResult list(String query) {
        return mvc.get()
                .uri(ADMIN_ORDERS + query)
                .header("Authorization", "Bearer " + token(staff, "STAFF"))
                .exchange();
    }

    private MvcTestResult get(UUID account, String number) {
        return mvc.get()
                .uri("/api/v1/orders/" + number)
                .header("Authorization", "Bearer " + token(account, "CUSTOMER"))
                .exchange();
    }

    private String token(UUID account, String role) {
        Instant now = Instant.now();
        return encoder.encode(
                        JwtEncoderParameters.from(
                                JwtClaimsSet.builder()
                                        .issuer("strideshop")
                                        .subject(account.toString())
                                        .claim("roles", List.of(role))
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

    /** Polls PostgreSQL until a session waits on a row lock: the second staff's UPDATE. */
    private void waitUntilSomebodyWaitsOnALock() throws InterruptedException {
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
            Thread.sleep(20);
        }
        throw new AssertionError("nobody waited on the order row");
    }

    // ---- reading the database ----

    private FakePaymentProvider fake() {
        return (FakePaymentProvider) provider;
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

    /** Who made each change, oldest first; {@code "-"} for the system. */
    private List<String> changedBy(String number) {
        return jdbc.sql(
                        "SELECT coalesce(h.changed_by::text, '-') FROM"
                                + " ordering.order_status_history h JOIN ordering.orders o ON"
                                + " o.id = h.order_id WHERE o.order_number = ? ORDER BY"
                                + " h.position")
                .param(number)
                .query(String.class)
                .list();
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
