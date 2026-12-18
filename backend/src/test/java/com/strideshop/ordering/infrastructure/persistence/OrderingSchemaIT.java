package com.strideshop.ordering.infrastructure.persistence;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.transaction.annotation.Transactional;

import com.strideshop.support.IntegrationTest;

/**
 * V5__ordering.sql and V6__inventory_reservation.sql (ORD-01): the schema accepts a valid order
 * with its hold and rejects the data the domain rejects (FR-ORD-01..03, FR-CHK-02, FR-CHK-09). Each
 * test runs in a transaction that is rolled back.
 */
@IntegrationTest
@Transactional
class OrderingSchemaIT {

    @Autowired JdbcClient jdbc;

    private final UUID orderId = UUID.randomUUID();
    private final UUID reservationId = UUID.randomUUID();

    @BeforeEach
    void validOrderWithReservation() {
        jdbc.sql(
                        "INSERT INTO ordering.orders (id, order_number, email, ship_full_name,"
                                + " ship_phone, ship_line1, ship_province, currency, subtotal,"
                                + " shipping_fee, total, payment_method, status, placed_at)"
                                + " VALUES (?, 'SS-2026-000001', 'guest@example.com', 'Nguyen Van"
                                + " A', '0900000000', '1 Duong ABC', 'Ha Noi', 'VND', 1800000,"
                                + " 30000, 1830000, 'CARD', 'PENDING_PAYMENT', now())")
                .param(orderId)
                .update();
        jdbc.sql(
                        "INSERT INTO ordering.order_line VALUES (?, 0, ?, 'Evo Runner 2', 'Midnight"
                                + " Black', '42', '/seed-img/1.svg', 900000, 2)")
                .params(orderId, UUID.randomUUID())
                .update();
        jdbc.sql(
                        "INSERT INTO ordering.order_status_history (order_id, position,"
                                + " to_status, changed_at, note) VALUES (?, 0, 'PENDING_PAYMENT',"
                                + " now(), 'placed')")
                .param(orderId)
                .update();
        jdbc.sql(
                        "INSERT INTO inventory.reservation (id, order_id, status, created_at,"
                                + " expires_at) VALUES (?, ?, 'ACTIVE', now(), now() + interval"
                                + " '15 minutes')")
                .params(reservationId, orderId)
                .update();
        jdbc.sql("INSERT INTO inventory.reservation_line VALUES (?, ?, 2)")
                .params(reservationId, UUID.randomUUID())
                .update();
    }

    @Test
    void validOrder_isStoredWithDefaults() {
        var row =
                jdbc.sql(
                                "SELECT ship_line2 || '|' || discount || '|' || refund_required"
                                        + " || '|' || version FROM ordering.orders WHERE id = ?")
                        .param(orderId)
                        .query(String.class)
                        .single();
        assertThat(row).isEqualTo("|0|false|0");
    }

    @Test
    void orderNumberCounter_hasOneRowPerYear() {
        jdbc.sql("INSERT INTO ordering.order_number_counter VALUES (2095, 1)").update();

        assertThatThrownBy(
                        () ->
                                jdbc.sql(
                                                "INSERT INTO ordering.order_number_counter VALUES"
                                                        + " (2095, 2)")
                                        .update())
                .isInstanceOf(DuplicateKeyException.class);
    }

    @ParameterizedTest
    @CsvSource({"2096, 0", "1999, 1", "10000, 1"})
    void orderNumberCounter_refusesNumbersBelowOne_andYearsOutsideTheFormat(int year, long last) {
        assertThatThrownBy(
                        () ->
                                jdbc.sql("INSERT INTO ordering.order_number_counter VALUES (?, ?)")
                                        .params(year, last)
                                        .update())
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void theSingleOrderNumberSequence_isGone() {
        assertThat(
                        jdbc.sql(
                                        "SELECT count(*) FROM pg_sequences WHERE schemaname ="
                                            + " 'ordering' AND sequencename = 'order_number_seq'")
                                .query(Long.class)
                                .single())
                .isZero();
    }

    @Test
    void deletingOrder_cascadesToLinesAndHistory() {
        jdbc.sql("DELETE FROM ordering.orders WHERE id = ?").param(orderId).update();

        for (String table : new String[] {"order_line", "order_status_history"}) {
            assertThat(
                            jdbc.sql("SELECT count(*) FROM ordering." + table)
                                    .query(Long.class)
                                    .single())
                    .as(table)
                    .isZero();
        }
    }

    /**
     * V30 (REV-07, B-4): no index guards "one order per cart" any more. Placing takes the items out
     * of the cart in the same transaction, so the cart's own optimistic lock stops a second order
     * of the same cart state (CheckoutConcurrencyIT); the table itself allows any number.
     */
    @Test
    void ordersOfOneCart_areNotLimitedByTheTable_theCartsLockIsTheGuard() {
        UUID cart = UUID.randomUUID();
        jdbc.sql("UPDATE ordering.orders SET cart_id = ? WHERE id = ?")
                .params(cart, orderId)
                .update();
        String copy =
                "INSERT INTO ordering.orders (id, order_number, cart_id, email, ship_full_name,"
                        + " ship_phone, ship_line1, ship_province, currency, subtotal,"
                        + " shipping_fee, total, payment_method, status, placed_at) SELECT"
                        + " gen_random_uuid(), ?, cart_id, email, ship_full_name, ship_phone,"
                        + " ship_line1, ship_province, currency, subtotal, shipping_fee, total,"
                        + " payment_method, ?, placed_at FROM ordering.orders WHERE id = ?";

        jdbc.sql(copy).params("SS-2026-000002", "PENDING_PAYMENT", orderId).update();
        jdbc.sql(copy).params("SS-2026-000003", "PENDING_PAYMENT", orderId).update();

        assertThat(
                        jdbc.sql("SELECT count(*) FROM ordering.orders WHERE cart_id = ?")
                                .param(cart)
                                .query(Long.class)
                                .single())
                .isEqualTo(3);
    }

    /** Each row breaks exactly one rule; the error must name the constraint that caught it. */
    @ParameterizedTest(name = "{0}")
    @CsvSource(
            delimiter = '|',
            value = {
                "uk_orders_order_number        | INSERT INTO ordering.orders (id, order_number,"
                        + " email, ship_full_name, ship_phone, ship_line1, ship_province,"
                        + " currency, subtotal, shipping_fee, total, payment_method, status,"
                        + " placed_at) SELECT gen_random_uuid(), order_number, email,"
                        + " ship_full_name, ship_phone, ship_line1, ship_province, currency,"
                        + " subtotal, shipping_fee, total, payment_method, status, placed_at"
                        + " FROM ordering.orders",
                "ck_orders_order_number_format | UPDATE ordering.orders SET order_number ="
                        + " 'SS-26-1'",
                "ck_orders_money_non_negative  | UPDATE ordering.orders SET shipping_fee = -1,"
                        + " total = subtotal - 1",
                "ck_orders_discount            | UPDATE ordering.orders SET discount = subtotal +"
                        + " 1, total = shipping_fee - 1",
                "ck_orders_total               | UPDATE ordering.orders SET total = total + 1",
                "ck_orders_payment_method      | UPDATE ordering.orders SET payment_method ="
                        + " 'PAYPAL'",
                "ck_orders_status              | UPDATE ordering.orders SET status = 'REFUNDED'",
                "ck_orders_currency            | UPDATE ordering.orders SET currency = 'USD'",
                "uk_order_line_sku             | INSERT INTO ordering.order_line SELECT"
                        + " order_id, 1, sku_id, product_name, color_name, size_label, image_url,"
                        + " unit_price, 1 FROM ordering.order_line",
                "ck_order_line_quantity        | UPDATE ordering.order_line SET quantity = 6",
                "ck_order_line_unit_price      | UPDATE ordering.order_line SET unit_price = -1",
                "fk_order_line_order           | UPDATE ordering.order_line SET order_id ="
                        + " gen_random_uuid()",
                "uk_reservation_order          | INSERT INTO inventory.reservation (id,"
                        + " order_id, status, created_at, expires_at) SELECT gen_random_uuid(),"
                        + " order_id, 'ACTIVE', created_at, expires_at FROM inventory.reservation",
                "ck_reservation_status         | UPDATE inventory.reservation SET status ="
                        + " 'EXPIRED'",
                "ck_reservation_expiry         | UPDATE inventory.reservation SET expires_at ="
                        + " created_at",
                "ck_reservation_line_quantity  | UPDATE inventory.reservation_line SET quantity"
                        + " = 0",
                "pk_reservation_line           | INSERT INTO inventory.reservation_line SELECT *"
                        + " FROM inventory.reservation_line",
            })
    void invalidData_isRejected(String constraint, String sql) {
        assertThatThrownBy(() -> jdbc.sql(sql).update())
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining(constraint);
    }
}
