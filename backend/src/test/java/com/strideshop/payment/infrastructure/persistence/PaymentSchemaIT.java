package com.strideshop.payment.infrastructure.persistence;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.transaction.annotation.Transactional;

import com.strideshop.support.IntegrationTest;

/**
 * V14__payment_module.sql (ARCH-01, ADR-0012): the schema accepts a payment with its attempt and
 * rejects the data the domain rejects. Each test runs in a transaction that is rolled back.
 */
@IntegrationTest
@Transactional
class PaymentSchemaIT {

    @Autowired JdbcClient jdbc;

    private final UUID paymentId = UUID.randomUUID();

    @BeforeEach
    void validPaymentWithAttempt() {
        jdbc.sql(
                        "INSERT INTO payment.payment (id, order_id, order_number, currency, amount,"
                                + " status, created_at, updated_at) VALUES (?, ?,"
                                + " 'SS-2026-000001', 'VND', 930000, 'AWAITING', now(), now())")
                .params(paymentId, UUID.randomUUID())
                .update();
        jdbc.sql(
                        "INSERT INTO payment.payment_attempt (id, payment_id, position, provider,"
                                + " provider_ref, status, created_at, updated_at) VALUES (?, ?, 1,"
                                + " 'STRIPE', 'pi_3Abc', 'OPEN', now(), now())")
                .params(UUID.randomUUID(), paymentId)
                .update();
    }

    @Test
    void paidPayment_keepsTheRefOfTheAttemptThatPaid() {
        jdbc.sql(
                        "UPDATE payment.payment SET status = 'PAID', paid_ref = 'pi_3Abc' WHERE id"
                                + " = ?")
                .param(paymentId)
                .update();

        assertThat(
                        jdbc.sql("SELECT status || '|' || paid_ref FROM payment.payment")
                                .query(String.class)
                                .single())
                .isEqualTo("PAID|pi_3Abc");
    }

    /** V19 (ORD-09): a paid payment may owe a refund, and keeps the time once refunded. */
    @Test
    void paidPayment_mayOweARefund_untilRefunded() {
        jdbc.sql(
                        "UPDATE payment.payment SET status = 'PAID', paid_ref = 'pi_3Abc',"
                                + " refund_requested_at = now() WHERE id = ?")
                .param(paymentId)
                .update();
        jdbc.sql("UPDATE payment.payment SET status = 'REFUNDED' WHERE id = ?")
                .param(paymentId)
                .update();

        assertThat(
                        jdbc.sql("SELECT refund_requested_at IS NOT NULL FROM" + " payment.payment")
                                .query(Boolean.class)
                                .single())
                .isTrue();
    }

    @Test
    void deletingAPayment_deletesItsAttempts() {
        jdbc.sql("DELETE FROM payment.payment WHERE id = ?").param(paymentId).update();

        assertThat(
                        jdbc.sql("SELECT count(*) FROM payment.payment_attempt")
                                .query(Long.class)
                                .single())
                .isZero();
    }

    @Test
    void oldTablesAreGone_theDedupeTableMoved() {
        assertThat(
                        jdbc.sql(
                                        "SELECT string_agg(table_schema || '.' || table_name, ','"
                                                + " ORDER BY table_schema, table_name) FROM"
                                                + " information_schema.tables WHERE table_name IN"
                                                + " ('payment', 'processed_webhook_event',"
                                                + " 'processed_provider_event')")
                                .query(String.class)
                                .single())
                .isEqualTo("payment.payment,payment.processed_provider_event");
    }

    /** Each row breaks exactly one rule; the error must name the constraint that caught it. */
    @ParameterizedTest(name = "{0}")
    @CsvSource(
            delimiter = '|',
            value = {
                "uk_payment_order             | INSERT INTO payment.payment (id, order_id,"
                        + " order_number, currency, amount, status, created_at, updated_at)"
                        + " SELECT gen_random_uuid(), order_id, order_number, currency, amount,"
                        + " status, created_at, updated_at FROM payment.payment",
                "ck_payment_status            | UPDATE payment.payment SET status = 'PENDING'",
                "ck_payment_amount            | UPDATE payment.payment SET amount = 0",
                "ck_payment_currency          | UPDATE payment.payment SET currency = 'USD'",
                "ck_payment_paid_ref          | UPDATE payment.payment SET status = 'PAID'",
                "ck_payment_paid_ref          | UPDATE payment.payment SET paid_ref = 'pi_3Abc'",
                "ck_payment_refund_requested  | UPDATE payment.payment SET refund_requested_at ="
                        + " now()",
                "uk_payment_attempt_position  | INSERT INTO payment.payment_attempt SELECT"
                        + " gen_random_uuid(), payment_id, position, provider, 'pi_other',"
                        + " status, created_at, updated_at FROM payment.payment_attempt",
                "uk_payment_attempt_ref       | INSERT INTO payment.payment_attempt SELECT"
                        + " gen_random_uuid(), payment_id, 2, provider, provider_ref, status,"
                        + " created_at, updated_at FROM payment.payment_attempt",
                "ck_payment_attempt_provider  | UPDATE payment.payment_attempt SET provider ="
                        + " 'MOMO'",
                "ck_payment_attempt_status    | UPDATE payment.payment_attempt SET status ="
                        + " 'PENDING'",
                "ck_payment_attempt_position  | UPDATE payment.payment_attempt SET position = 0",
                "fk_payment_attempt_payment   | UPDATE payment.payment_attempt SET payment_id ="
                        + " gen_random_uuid()",
            })
    void invalidData_isRejected(String constraint, String sql) {
        assertThatThrownBy(() -> jdbc.sql(sql).update())
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining(constraint);
    }
}
