package com.strideshop.ordering.infrastructure.restapi;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Currency;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;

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
import com.strideshop.inventory.domain.exception.StockShortageException;
import com.strideshop.inventory.domain.model.StockItem;
import com.strideshop.inventory.infrastructure.adapter.StockItemPersistenceAdapter;
import com.strideshop.ordering.application.dto.PlaceOrderCommand;
import com.strideshop.ordering.application.port.driving.PlaceOrderUseCase;
import com.strideshop.ordering.domain.exception.CartChangedException;
import com.strideshop.ordering.domain.exception.CartEmptyException;
import com.strideshop.ordering.domain.model.PaymentMethod;
import com.strideshop.ordering.domain.model.ShippingAddress;
import com.strideshop.ordering.domain.model.ShippingMethod;
import com.strideshop.support.AsyncTasks;
import com.strideshop.support.IntegrationTest;
import com.zaxxer.hikari.HikariDataSource;

/**
 * ORD-03 acceptance (FR-CHK-02/03, NFR-CONS-01): {@value #BUYERS} guests check out the last {@value
 * #PAIRS} pairs at the same instant, each from their own cart. Exactly {@value #PAIRS} orders exist
 * afterwards, everybody else gets {@code INSUFFICIENT_STOCK}, and stock adds up.
 */
@IntegrationTest
class CheckoutConcurrencyIT {

    private static final int BUYERS = 20;
    private static final int PAIRS = 5;
    private static final Currency VND = Currency.getInstance("VND");

    /** One pair at 900,000 ₫ plus 30,000 ₫ delivery: what every buyer here saw (BD-12). */
    private static final Money TOTAL = Money.ofMinor(930_000, VND);

    @Autowired PlaceOrderUseCase placeOrder;
    @Autowired AddCartItemUseCase addToCart;
    @Autowired CategoryPersistenceAdapter categories;
    @Autowired ProductPersistenceAdapter products;
    @Autowired StockItemPersistenceAdapter stockItems;
    @Autowired JdbcClient jdbc;
    @Autowired HikariDataSource hikari;
    @Autowired AsyncTasks asyncTasks;

    private UUID sku;

    @BeforeEach
    void lastPairs() {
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
        stockItems.save(StockItem.of(sku, PAIRS));
    }

    @AfterEach
    void cleanUp() {
        asyncTasks.awaitIdle();
        for (String table :
                new String[] {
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

    @RepeatedTest(3)
    void lastFivePairs_twentyBuyers_exactlyFiveOrders() throws Exception {
        List<UUID> carts = new ArrayList<>();
        for (int i = 0; i < BUYERS; i++) {
            carts.add(
                    addToCart.execute(new AddCartItemCommand(CartOwner.guest(null), sku, 1)).id());
        }

        List<Outcome> outcomes = checkOutAtOnce(carts, PaymentMethod.COD);

        assertThat(outcomes).filteredOn(o -> o == Outcome.PLACED).hasSize(PAIRS);
        assertThat(outcomes).filteredOn(o -> o == Outcome.SHORT).hasSize(BUYERS - PAIRS);
        assertThat(count("SELECT count(*) FROM ordering.orders")).isEqualTo(PAIRS);
        assertThat(stock()).isEqualTo("0|0");
        // ORD-12: the 15 who found no stock rolled their number back with their order
        assertOrderNumbersAreConsecutive();
        // the audit trail explains every unit: 5 held, 5 sold, nothing else
        assertThat(
                        count(
                                "SELECT count(*) FROM inventory.inventory_movement WHERE reason ="
                                        + " 'RESERVE'"))
                .isEqualTo(PAIRS);
        assertThat(
                        count(
                                "SELECT count(*) FROM inventory.inventory_movement WHERE reason ="
                                        + " 'COMMIT'"))
                .isEqualTo(PAIRS);
    }

    @RepeatedTest(3)
    void cardBuyers_holdNeverExceedsStock() throws Exception {
        List<UUID> carts = new ArrayList<>();
        for (int i = 0; i < BUYERS; i++) {
            carts.add(
                    addToCart.execute(new AddCartItemCommand(CartOwner.guest(null), sku, 1)).id());
        }

        List<Outcome> outcomes = checkOutAtOnce(carts, PaymentMethod.CARD);

        assertThat(outcomes).filteredOn(o -> o == Outcome.PLACED).hasSize(PAIRS);
        assertThat(stock()).isEqualTo(PAIRS + "|" + PAIRS);
        assertThat(count("SELECT count(*) FROM inventory.reservation WHERE status = 'ACTIVE'"))
                .isEqualTo(PAIRS);
        assertThat(count("SELECT count(*) FROM payment.payment WHERE status = 'AWAITING'"))
                .isEqualTo(PAIRS); // the losers rolled back their payment with their order
    }

    /**
     * REV-07 (B-4): eight tabs place a card order from one cart at once. No unique index is left
     * for this: the bought pair leaves the cart inside the placing transaction, so the cart's own
     * optimistic lock lets one tab through and turns every other one into CART_CHANGED.
     */
    @RepeatedTest(3)
    void oneCart_cardOrderFromEightTabsAtOnce_isOneWaitingOrder_andOneHold() throws Exception {
        UUID cart = addToCart.execute(new AddCartItemCommand(CartOwner.guest(null), sku, 1)).id();

        List<Outcome> outcomes = checkOutAtOnce(Collections.nCopies(8, cart), PaymentMethod.CARD);

        assertThat(outcomes).containsOnlyOnce(Outcome.PLACED).doesNotContain(Outcome.SHORT);
        assertThat(
                        count(
                                "SELECT count(*) FROM ordering.orders WHERE status ="
                                        + " 'PENDING_PAYMENT'"))
                .isOne();
        assertThat(stock()).isEqualTo(PAIRS + "|1");
        assertThat(count("SELECT count(*) FROM payment.payment WHERE status = 'AWAITING'")).isOne();
    }

    /**
     * ORD-11, REV-07 (B-4): eight tabs place a cash order from one cart at once. Every tab reads
     * the same cart version and passes every check up to taking the pair out of the cart; there the
     * cart's optimistic lock stops all but one.
     */
    @RepeatedTest(3)
    void oneCart_cashOrderFromEightTabsAtOnce_isOneOrder_andOnePairSold() throws Exception {
        UUID cart = addToCart.execute(new AddCartItemCommand(CartOwner.guest(null), sku, 1)).id();

        List<Outcome> outcomes = checkOutAtOnce(Collections.nCopies(8, cart), PaymentMethod.COD);

        assertThat(outcomes).containsOnlyOnce(Outcome.PLACED).doesNotContain(Outcome.SHORT);
        assertThat(count("SELECT count(*) FROM ordering.orders")).isOne();
        assertThat(count("SELECT count(*) FROM cart.cart_line")).isZero();
        assertThat(stock()).isEqualTo((PAIRS - 1) + "|0");
        assertThat(
                        count(
                                "SELECT count(*) FROM inventory.inventory_movement WHERE reason ="
                                        + " 'COMMIT'"))
                .isOne();
    }

    @Test
    void moreBuyersThanPooledConnections_everyOrderIsPlaced_andEveryCartEmptied() throws Exception {
        // REV-03: an order must not need a second connection. While AFTER_COMMIT listeners ran on
        // the same thread and opened another transaction, as many orders as the pool has
        // connections waited for each other until the pool timed out. Since REV-07 the cart is
        // emptied inside the placing transaction itself.
        int buyers = 5 * hikari.getMaximumPoolSize();
        jdbc.sql("UPDATE inventory.stock_item SET on_hand = ?").param(buyers).update();
        List<UUID> carts = new ArrayList<>();
        for (int i = 0; i < buyers; i++) {
            carts.add(
                    addToCart.execute(new AddCartItemCommand(CartOwner.guest(null), sku, 1)).id());
        }

        List<Outcome> outcomes = checkOutAtOnce(carts, PaymentMethod.COD);

        assertThat(outcomes).hasSize(buyers).containsOnly(Outcome.PLACED);
        assertThat(stock()).isEqualTo("0|0");
        assertOrderNumbersAreConsecutive();
        assertThat(count("SELECT count(*) FROM cart.cart_line")).isZero();
    }

    /** ORD-12: the numbers of the orders placed are distinct and leave no gap between them. */
    private void assertOrderNumbersAreConsecutive() {
        List<Long> numbers =
                jdbc.sql(
                                "SELECT substring(order_number FROM 9)::bigint FROM ordering.orders"
                                        + " ORDER BY 1")
                        .query(Long.class)
                        .list();
        assertThat(numbers).doesNotHaveDuplicates();
        assertThat(numbers.getLast() - numbers.getFirst() + 1).isEqualTo(numbers.size());
    }

    private enum Outcome {
        PLACED,
        SHORT,
        /**
         * Lost to a concurrent placing from the same cart (409 CART_CHANGED, or cart now empty).
         */
        LOST_RACE
    }

    /** Every buyer starts at the same instant on a virtual thread; any other error fails. */
    private List<Outcome> checkOutAtOnce(List<UUID> carts, PaymentMethod paymentMethod)
            throws Exception {
        // what each buyer saw on the checkout page, read before anybody places
        Map<UUID, Long> versions = new HashMap<>();
        carts.forEach(cart -> versions.put(cart, cartVersion(cart)));
        CountDownLatch go = new CountDownLatch(1);
        List<Future<Outcome>> futures = new ArrayList<>();
        try (ExecutorService pool = Executors.newVirtualThreadPerTaskExecutor()) {
            for (UUID cart : carts) {
                futures.add(
                        pool.submit(
                                () -> {
                                    go.await();
                                    try {
                                        placeOrder.place(
                                                command(cart, versions.get(cart), paymentMethod));
                                        return Outcome.PLACED;
                                    } catch (StockShortageException e) {
                                        return Outcome.SHORT;
                                    } catch (CartChangedException | CartEmptyException e) {
                                        // the same cart's tabs racing: the winner took the pair
                                        // out of the cart after this tab read it, or before
                                        return Outcome.LOST_RACE;
                                    }
                                }));
            }
            go.countDown();
        }
        List<Outcome> outcomes = new ArrayList<>();
        for (Future<Outcome> future : futures) {
            outcomes.add(future.get());
        }
        return outcomes;
    }

    private long cartVersion(UUID cart) {
        return jdbc.sql("SELECT version FROM cart.cart WHERE id = ?")
                .param(cart)
                .query(Long.class)
                .single();
    }

    private static PlaceOrderCommand command(
            UUID cart, long cartVersion, PaymentMethod paymentMethod) {
        return new PlaceOrderCommand(
                null,
                cart,
                new Email("guest@example.com"),
                new ShippingAddress(
                        "Nguyen Van A", "0900000000", "1 Duong ABC", null, null, null, "Ha Noi"),
                ShippingMethod.STANDARD,
                paymentMethod,
                TOTAL,
                cartVersion);
    }

    private String stock() {
        return jdbc.sql(
                        "SELECT on_hand || '|' || reserved FROM inventory.stock_item WHERE"
                                + " sku_id = ?")
                .param(sku)
                .query(String.class)
                .single();
    }

    private long count(String sql) {
        return jdbc.sql(sql).query(Long.class).single();
    }
}
