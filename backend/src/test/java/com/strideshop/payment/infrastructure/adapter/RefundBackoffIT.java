package com.strideshop.payment.infrastructure.adapter;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Currency;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;

import com.strideshop.common.domain.model.Money;
import com.strideshop.payment.application.port.driven.LateRefundsPort;
import com.strideshop.payment.application.port.driven.PendingRefundsPort;
import com.strideshop.payment.domain.model.Payment;
import com.strideshop.payment.domain.model.PaymentProvider;
import com.strideshop.support.IntegrationTest;

/**
 * PAY-01 (TD-23): a refund that keeps failing is postponed, so it no longer fills the batch; the
 * refunds behind it get their turn, and it comes back once its wait is over.
 */
@IntegrationTest
class RefundBackoffIT {

    private static final Instant NOW = Instant.parse("2026-12-20T10:00:00Z");
    private static final Money AMOUNT = Money.ofMinor(930_000, Currency.getInstance("VND"));
    private static final int BATCH = 50;

    @Autowired PaymentPersistenceAdapter payments;
    @Autowired PendingRefundsJdbcAdapter pending;
    @Autowired LateRefundsJdbcAdapter late;
    @Autowired JdbcClient jdbc;

    @AfterEach
    void cleanUp() {
        jdbc.sql("DELETE FROM payment.payment").update();
        jdbc.sql("DELETE FROM payment.late_refund").update();
    }

    private UUID owedRefund(int seq, Instant requestedAt) {
        UUID orderId = UUID.randomUUID();
        Payment payment = Payment.open(orderId, "SS-2026-%06d".formatted(seq), AMOUNT);
        payment.recordAttempt(PaymentProvider.FAKE, "pi_backoff_" + seq);
        payment.confirm("pi_backoff_" + seq, requestedAt);
        payment.requestRefund(requestedAt);
        payments.save(payment);
        return orderId;
    }

    @Test
    void sixtyFailingRefunds_doNotBlockTheSixtyFirst() {
        List<UUID> failing = new ArrayList<>();
        for (int i = 1; i <= 60; i++) {
            failing.add(owedRefund(i, NOW.minus(Duration.ofHours(2)).plusSeconds(i)));
        }
        UUID behind = owedRefund(61, NOW.minus(Duration.ofHours(1)));

        // before PAY-01 the batch of 50 was the same 50 failing refunds, every minute
        assertThat(pending.due(NOW, BATCH))
                .hasSize(BATCH)
                .noneMatch(d -> d.orderId().equals(behind));

        failing.forEach(id -> pending.retryLater(id, 1, NOW.plus(Duration.ofMinutes(1))));

        assertThat(pending.due(NOW, BATCH)).containsExactly(new PendingRefundsPort.Due(behind, 0));
        assertThat(pending.due(NOW.plus(Duration.ofMinutes(1)), BATCH))
                .hasSize(BATCH)
                .first()
                .isEqualTo(new PendingRefundsPort.Due(failing.getFirst(), 1));
    }

    @Test
    void postponing_doesNotTouchTheVersion() {
        UUID orderId = owedRefund(1, NOW);
        long before = version(orderId);

        pending.retryLater(orderId, 3, NOW.plus(Duration.ofMinutes(30)));

        assertThat(version(orderId)).isEqualTo(before);
    }

    @Test
    void lateMoney_isPostponedTheSameWay() {
        late.owe("pi_late_failing", NOW.minusSeconds(60));
        late.owe("pi_late_behind", NOW);

        late.retryLater("pi_late_failing", 2, NOW.plus(Duration.ofMinutes(5)));

        assertThat(late.due(NOW, BATCH))
                .containsExactly(new LateRefundsPort.Due("pi_late_behind", 0));
        assertThat(late.due(NOW.plus(Duration.ofMinutes(5)), BATCH))
                .containsExactly(
                        new LateRefundsPort.Due("pi_late_failing", 2),
                        new LateRefundsPort.Due("pi_late_behind", 0));
    }

    private long version(UUID orderId) {
        return jdbc.sql("SELECT version FROM payment.payment WHERE order_id = ?")
                .param(orderId)
                .query(Long.class)
                .single();
    }
}
