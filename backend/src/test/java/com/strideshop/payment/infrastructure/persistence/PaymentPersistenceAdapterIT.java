package com.strideshop.payment.infrastructure.persistence;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.util.Currency;
import java.util.UUID;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

import com.strideshop.common.domain.model.Money;
import com.strideshop.payment.domain.model.AttemptStatus;
import com.strideshop.payment.domain.model.Payment;
import com.strideshop.payment.domain.model.PaymentProvider;
import com.strideshop.payment.domain.model.PaymentStatus;
import com.strideshop.payment.infrastructure.adapter.PaymentPersistenceAdapter;
import com.strideshop.support.IntegrationTest;

/** ADR-0012: a payment and its attempts survive the round trip; concurrent writers are caught. */
@IntegrationTest
class PaymentPersistenceAdapterIT {

    private static final Instant NOW = Instant.parse("2026-12-12T10:00:00Z");
    private static final Money AMOUNT = Money.ofMinor(930_000, Currency.getInstance("VND"));

    @Autowired PaymentPersistenceAdapter adapter;
    @Autowired PlatformTransactionManager transactions;
    @Autowired JdbcClient jdbc;

    private final UUID orderId = UUID.randomUUID();

    @AfterEach
    void cleanUp() {
        jdbc.sql("DELETE FROM payment.payment").update();
    }

    @Test
    void roundTrip_keepsEveryField_andAttemptsInTheirOrder() {
        Payment payment = Payment.open(orderId, "SS-2026-000051", AMOUNT, NOW);
        payment.recordAttempt(PaymentProvider.FAKE, "pi_fake_1", NOW);
        payment.attemptCanceled("pi_fake_1", NOW.plusSeconds(60));
        payment.recordAttempt(PaymentProvider.FAKE, "pi_fake_2", NOW.plusSeconds(120));
        payment.confirm("pi_fake_2", NOW.plusSeconds(180));
        adapter.save(payment);

        Payment loaded = adapter.findByOrderId(orderId).orElseThrow();

        assertThat(loaded.getId()).isEqualTo(payment.getId());
        assertThat(loaded.getOrderNumber()).isEqualTo("SS-2026-000051");
        assertThat(loaded.getAmount()).isEqualTo(AMOUNT);
        assertThat(loaded.getStatus()).isEqualTo(PaymentStatus.PAID);
        assertThat(loaded.getPaidRef()).isEqualTo("pi_fake_2");
        assertThat(loaded.getCreatedAt()).isEqualTo(NOW);
        assertThat(loaded.getUpdatedAt()).isEqualTo(NOW.plusSeconds(180));
        assertThat(loaded.getAttempts())
                .extracting(a -> a.getPosition() + "|" + a.getProviderRef() + "|" + a.getStatus())
                .containsExactly("1|pi_fake_1|CANCELED", "2|pi_fake_2|SUCCEEDED");
        assertThat(adapter.findByProviderRef("pi_fake_1").orElseThrow().getId())
                .isEqualTo(payment.getId());
        assertThat(adapter.findByProviderRef("pi_unknown")).isEmpty();
        assertThat(adapter.findByOrderId(UUID.randomUUID())).isEmpty();
    }

    @Test
    void updatingAnAttempt_changesThatRowOnly() {
        Payment payment = Payment.open(orderId, "SS-2026-000052", AMOUNT, NOW);
        payment.recordAttempt(PaymentProvider.FAKE, "pi_fake_1", NOW);
        adapter.save(payment);

        Payment loaded = adapter.findByOrderId(orderId).orElseThrow();
        loaded.attemptCanceled("pi_fake_1", NOW.plusSeconds(60));
        adapter.save(loaded);

        assertThat(
                        jdbc.sql(
                                        "SELECT count(*) || '|' || min(status) FROM"
                                                + " payment.payment_attempt")
                                .query(String.class)
                                .single())
                .isEqualTo("1|" + AttemptStatus.CANCELED);
    }

    @Test
    void twoWritersOfTheSamePayment_theSecondFails_evenWhenOnlyAddingAnAttempt() {
        adapter.save(Payment.open(orderId, "SS-2026-000053", AMOUNT, NOW));
        TransactionTemplate first = new TransactionTemplate(transactions);
        TransactionTemplate second = new TransactionTemplate(transactions);
        second.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);

        assertThatThrownBy(
                        () ->
                                first.executeWithoutResult(
                                        tx -> {
                                            Payment mine =
                                                    adapter.findByOrderId(orderId).orElseThrow();
                                            second.executeWithoutResult(
                                                    inner -> {
                                                        Payment theirs =
                                                                adapter.findByOrderId(orderId)
                                                                        .orElseThrow();
                                                        theirs.recordAttempt(
                                                                PaymentProvider.FAKE,
                                                                "pi_theirs",
                                                                NOW);
                                                        adapter.save(theirs);
                                                    });
                                            mine.recordAttempt(
                                                    PaymentProvider.FAKE, "pi_mine", NOW);
                                            adapter.save(mine);
                                        }))
                // the position constraint or the version, whichever Hibernate flushes first: both
                // are
                // a DataAccessException, which StartPaymentAttemptService retries once
                .isInstanceOf(DataAccessException.class);

        assertThat(adapter.findByOrderId(orderId).orElseThrow().getAttempts())
                .singleElement()
                .satisfies(a -> assertThat(a.getProviderRef()).isEqualTo("pi_theirs"));
    }
}
