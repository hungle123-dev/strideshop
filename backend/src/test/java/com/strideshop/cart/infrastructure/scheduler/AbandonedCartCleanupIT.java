package com.strideshop.cart.infrastructure.scheduler;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;

import com.strideshop.cart.application.port.driving.PurgeAbandonedCartsUseCase;
import com.strideshop.cart.application.port.driving.PurgeAbandonedCartsUseCase.PurgeRun;
import com.strideshop.cart.infrastructure.adapter.AbandonedCartJdbcAdapter;
import com.strideshop.support.IntegrationTest;

/**
 * CART-06 acceptance (DISC-01, BD-09) on the real tables: which carts the nightly cleanup removes
 * and which it must leave alone.
 */
@IntegrationTest
class AbandonedCartCleanupIT {

    private static final Instant NOW = Instant.parse("2026-12-16T20:23:00Z");

    @Autowired PurgeAbandonedCartsUseCase purge;
    @Autowired AbandonedCartJdbcAdapter carts;
    @Autowired AbandonedCartCleanupJob job;
    @Autowired JdbcClient jdbc;

    @AfterEach
    void cleanUp() {
        jdbc.sql("DELETE FROM ordering.orders").update();
        jdbc.sql("DELETE FROM cart.cart").update();
        // job.run() goes through ShedLock and leaves its lock row; other job ITs count those rows
        jdbc.sql("DELETE FROM common.shedlock WHERE name = 'abandoned-cart-cleanup'").update();
    }

    @Test
    void guestCartUntouchedForThirtyDays_isDeletedWithItsLines_everyOtherCartStays() {
        UUID abandoned = cart(null, daysAgo(31));
        UUID recentGuest = cart(null, daysAgo(29));
        UUID oldMember = cart(UUID.randomUUID(), daysAgo(200));

        PurgeRun run = purge.purge(NOW, 500, 200);

        assertThat(run).isEqualTo(new PurgeRun(1, 0, 0));
        assertThat(cartIds()).containsExactlyInAnyOrder(recentGuest, oldMember);
        assertThat(count("SELECT count(*) FROM cart.cart_line WHERE cart_id = ?", abandoned))
                .isZero();
    }

    /**
     * BD-09: the shopper came back after 30 days and is paying by card right now. The order needs
     * the cart (purchased items leave it once paid), so the cart stays until the order settles.
     * Batches of one: the kept cart comes first and must not stop the one behind it.
     */
    @Test
    void cartWithACardPaymentInProgress_isKept_andDoesNotBlockTheCartsAfterIt() {
        UUID paying = cart(null, daysAgo(40));
        UUID abandoned = cart(null, daysAgo(35));
        pendingCardOrder(paying);

        PurgeRun run = purge.purge(NOW, 1, 200);

        assertThat(run).isEqualTo(new PurgeRun(1, 1, 0));
        assertThat(cartIds()).containsExactly(paying).doesNotContain(abandoned);
    }

    /** Many carts share an updated_at (one bulk import, one clock tick): the cursor still moves. */
    @Test
    void cartsWithTheSameLastChange_areAllReached_batchByBatch() {
        Instant same = daysAgo(50);
        for (int i = 0; i < 5; i++) {
            cart(null, same);
        }

        PurgeRun run = purge.purge(NOW, 2, 200);

        assertThat(run.deleted()).isEqualTo(5);
        assertThat(cartIds()).isEmpty();
    }

    /** Read in one statement, deleted in the next: a cart changed in between is no longer old. */
    @Test
    void cartChangedAfterTheBatchWasRead_survivesTheDelete() {
        UUID cart = cart(null, daysAgo(31));
        Instant before = NOW.minus(Duration.ofDays(30));
        assertThat(carts.findGuestCartsNotChangedSince(before, null, 10)).hasSize(1);

        jdbc.sql("UPDATE cart.cart SET updated_at = ? WHERE id = ?")
                .params(java.sql.Timestamp.from(NOW), cart)
                .update();

        assertThat(carts.deleteGuestCartsNotChangedSince(List.of(cart), before)).isZero();
        assertThat(cartIds()).containsExactly(cart);
    }

    @Test
    void theJob_runsTheCleanupWithItsConfiguredBatches() {
        cart(null, Instant.now().minus(Duration.ofDays(31)));

        assertThat(job.run().deleted()).isEqualTo(1);
    }

    private UUID cart(UUID customerId, Instant updatedAt) {
        UUID id = UUID.randomUUID();
        jdbc.sql(
                        "INSERT INTO cart.cart (id, customer_id, created_at, updated_at)"
                                + " VALUES (?, ?, ?, ?)")
                .params(
                        id,
                        customerId,
                        java.sql.Timestamp.from(updatedAt),
                        java.sql.Timestamp.from(updatedAt))
                .update();
        jdbc.sql("INSERT INTO cart.cart_line VALUES (?, 0, ?, 1)")
                .params(id, UUID.randomUUID())
                .update();
        return id;
    }

    private void pendingCardOrder(UUID cartId) {
        jdbc.sql(
                        "INSERT INTO ordering.orders (id, order_number, cart_id, cart_version,"
                                + " email, ship_full_name, ship_phone, ship_line1, ship_province,"
                                + " currency, subtotal, shipping_fee, total, payment_method,"
                                + " status, placed_at) VALUES (?, 'SS-2099-000001', ?, 0,"
                                + " 'guest@example.com', 'Nguyen Van A', '0900000000', '1 Duong"
                                + " ABC', 'Ha Noi', 'VND', 900000, 30000, 930000, 'CARD',"
                                + " 'PENDING_PAYMENT', now())")
                .params(UUID.randomUUID(), cartId)
                .update();
    }

    private static Instant daysAgo(int days) {
        return NOW.minus(Duration.ofDays(days));
    }

    private List<UUID> cartIds() {
        return jdbc.sql("SELECT id FROM cart.cart").query(UUID.class).list();
    }

    private long count(String sql, Object param) {
        return jdbc.sql(sql).param(param).query(Long.class).single();
    }
}
