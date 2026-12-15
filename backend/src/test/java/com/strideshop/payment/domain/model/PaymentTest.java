package com.strideshop.payment.domain.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.util.Currency;
import java.util.UUID;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import com.strideshop.common.domain.model.Money;
import com.strideshop.payment.domain.event.PaymentSucceededEvent;
import com.strideshop.payment.domain.exception.InvalidPaymentTransitionException;

/** ADR-0012, docs/03 §2.5 and §4.2: one payment per order, many attempts, one success. */
class PaymentTest {

    private static final Instant T0 = Instant.parse("2026-12-12T10:00:00Z");
    private static final Instant T1 = T0.plusSeconds(60);
    private static final Instant T2 = T0.plusSeconds(120);
    private static final UUID ORDER = UUID.fromString("0a000000-0000-4000-8000-000000000001");
    private static final Money AMOUNT = Money.ofMinor(930_000, Currency.getInstance("VND"));

    private static Payment awaiting() {
        return Payment.open(ORDER, "SS-2026-000001", AMOUNT, T0);
    }

    private static Payment withAttempt(String ref) {
        Payment payment = awaiting();
        payment.recordAttempt(PaymentProvider.STRIPE, ref, T0);
        return payment;
    }

    @Nested
    class Open {

        @Test
        void awaitsMoney_withNoAttempt() {
            Payment payment = Payment.open(ORDER, " SS-2026-000001 ", AMOUNT, T0);

            assertThat(payment.getId()).isNotNull();
            assertThat(payment.getOrderId()).isEqualTo(ORDER);
            assertThat(payment.getOrderNumber()).isEqualTo("SS-2026-000001");
            assertThat(payment.getAmount()).isEqualTo(AMOUNT);
            assertThat(payment.getStatus()).isEqualTo(PaymentStatus.AWAITING);
            assertThat(payment.getPaidRef()).isNull();
            assertThat(payment.getAttempts()).isEmpty();
            assertThat(payment.getCreatedAt()).isEqualTo(T0);
            assertThat(payment.getUpdatedAt()).isEqualTo(T0);
            assertThat(payment.isAcceptingAttempts()).isTrue();
            assertThat(payment.nextAttemptPosition()).isEqualTo(1);
            assertThat(payment.pullDomainEvents()).isEmpty();
        }

        @Test
        void amountMustBePositive() {
            Money zero = Money.ofMinor(0, Currency.getInstance("VND"));

            assertThatThrownBy(() -> Payment.open(ORDER, "SS-2026-000001", zero, T0))
                    .isInstanceOf(IllegalArgumentException.class);
        }

        @Test
        void needsOrderNumberAndAmountAndTime() {
            assertThatThrownBy(() -> Payment.open(null, "SS-2026-000001", AMOUNT, T0))
                    .isInstanceOf(IllegalArgumentException.class);
            assertThatThrownBy(() -> Payment.open(ORDER, " ", AMOUNT, T0))
                    .isInstanceOf(IllegalArgumentException.class);
            assertThatThrownBy(() -> Payment.open(ORDER, "SS-2026-000001", null, T0))
                    .isInstanceOf(IllegalArgumentException.class);
            assertThatThrownBy(() -> Payment.open(ORDER, "SS-2026-000001", AMOUNT, null))
                    .isInstanceOf(IllegalArgumentException.class);
        }
    }

    @Nested
    class RecordAttempt {

        @Test
        void addsAnOpenAttempt_numberedFromOne() {
            Payment payment = awaiting();

            PaymentAttempt attempt = payment.recordAttempt(PaymentProvider.STRIPE, " pi_1 ", T1);

            assertThat(attempt.getId()).isNotNull();
            assertThat(attempt.getPosition()).isEqualTo(1);
            assertThat(attempt.getProvider()).isEqualTo(PaymentProvider.STRIPE);
            assertThat(attempt.getProviderRef()).isEqualTo("pi_1");
            assertThat(attempt.getStatus()).isEqualTo(AttemptStatus.OPEN);
            assertThat(attempt.getCreatedAt()).isEqualTo(T1);
            assertThat(attempt.getUpdatedAt()).isEqualTo(T1);
            assertThat(attempt.isOpen()).isTrue();
            assertThat(payment.getAttempts()).containsExactly(attempt);
            assertThat(payment.getUpdatedAt()).isEqualTo(T1);
            assertThat(payment.nextAttemptPosition()).isEqualTo(2);
            assertThat(payment.findAttempt("pi_1")).contains(attempt);
            assertThat(payment.findAttempt("pi_other")).isEmpty();
        }

        @Test
        void sameRefAgain_returnsTheRecordedAttempt() {
            Payment payment = withAttempt("pi_1");
            PaymentAttempt first = payment.getAttempts().getFirst();

            assertThat(payment.recordAttempt(PaymentProvider.STRIPE, "pi_1", T1)).isSameAs(first);
            assertThat(payment.getAttempts()).hasSize(1);
            assertThat(payment.getUpdatedAt()).isEqualTo(T0);
        }

        @Test
        void evenWhenNoLongerAccepting_soLateMoneyCanBeRefunded() {
            Payment payment = awaiting();
            payment.close(T1);

            payment.recordAttempt(PaymentProvider.STRIPE, "pi_late", T2);

            assertThat(payment.getAttempts()).hasSize(1);
            assertThat(payment.isAcceptingAttempts()).isFalse();
        }

        @Test
        void openAttempts_newestFirst_withoutClosedOnes() {
            Payment payment = withAttempt("pi_1");
            payment.attemptCanceled("pi_1", T1);
            payment.recordAttempt(PaymentProvider.STRIPE, "pi_2", T1);
            payment.recordAttempt(PaymentProvider.STRIPE, "pi_3", T2);

            assertThat(payment.openAttempts())
                    .extracting(PaymentAttempt::getProviderRef)
                    .containsExactly("pi_3", "pi_2");
        }

        @Test
        void needsProviderAndRef() {
            Payment payment = awaiting();

            assertThatThrownBy(() -> payment.recordAttempt(null, "pi_1", T1))
                    .isInstanceOf(IllegalArgumentException.class);
            assertThatThrownBy(() -> payment.recordAttempt(PaymentProvider.STRIPE, " ", T1))
                    .isInstanceOf(IllegalArgumentException.class);
            assertThatThrownBy(() -> payment.recordAttempt(PaymentProvider.STRIPE, "pi_1", null))
                    .isInstanceOf(IllegalArgumentException.class);
        }

        @Test
        void attemptsCannotBeChangedFromOutside() {
            Payment payment = withAttempt("pi_1");

            assertThatThrownBy(() -> payment.getAttempts().clear())
                    .isInstanceOf(UnsupportedOperationException.class);
        }
    }

    @Nested
    class AttemptCanceled {

        @Test
        void attemptStopsBeingOpen() {
            Payment payment = withAttempt("pi_1");

            payment.attemptCanceled("pi_1", T1);

            PaymentAttempt attempt = payment.findAttempt("pi_1").orElseThrow();
            assertThat(attempt.getStatus()).isEqualTo(AttemptStatus.CANCELED);
            assertThat(attempt.getUpdatedAt()).isEqualTo(T1);
            assertThat(attempt.isOpen()).isFalse();
            assertThat(payment.getUpdatedAt()).isEqualTo(T1);
            assertThat(payment.getStatus()).isEqualTo(PaymentStatus.AWAITING);
        }

        @Test
        void twice_isFine() {
            Payment payment = withAttempt("pi_1");
            payment.attemptCanceled("pi_1", T1);

            payment.attemptCanceled("pi_1", T2);

            assertThat(payment.findAttempt("pi_1").orElseThrow().getUpdatedAt()).isEqualTo(T1);
        }

        @Test
        void afterSuccess_isRefused() {
            Payment payment = withAttempt("pi_1");
            payment.confirm("pi_1", T1);

            assertThatThrownBy(() -> payment.attemptCanceled("pi_1", T2))
                    .isInstanceOf(InvalidPaymentTransitionException.class)
                    .hasFieldOrPropertyWithValue("code", "PAYMENT_INVALID_TRANSITION")
                    .hasFieldOrPropertyWithValue("from", "SUCCEEDED")
                    .hasFieldOrPropertyWithValue("to", "CANCELED");
        }

        @Test
        void unknownRef_isAProgrammingError() {
            Payment payment = awaiting();

            assertThatThrownBy(() -> payment.attemptCanceled("pi_x", T1))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("pi_x");
        }
    }

    @Nested
    class Confirm {

        @Test
        void whileAwaiting_paysAndTellsOrdering() {
            Payment payment = withAttempt("pi_1");

            assertThat(payment.confirm("pi_1", T1)).isEqualTo(PaymentConfirmation.PAID);

            assertThat(payment.getStatus()).isEqualTo(PaymentStatus.PAID);
            assertThat(payment.getPaidRef()).isEqualTo("pi_1");
            assertThat(payment.getUpdatedAt()).isEqualTo(T1);
            assertThat(payment.findAttempt("pi_1").orElseThrow().getStatus())
                    .isEqualTo(AttemptStatus.SUCCEEDED);
            assertThat(payment.isAcceptingAttempts()).isFalse();
            assertThat(payment.pullDomainEvents())
                    .singleElement()
                    .isInstanceOfSatisfying(
                            PaymentSucceededEvent.class,
                            event -> {
                                assertThat(event.paymentId()).isEqualTo(payment.getId());
                                assertThat(event.orderId()).isEqualTo(ORDER);
                                assertThat(event.providerRef()).isEqualTo("pi_1");
                                assertThat(event.occurredAt()).isEqualTo(T1);
                                assertThat(event.eventId()).isNotNull();
                            });
        }

        @Test
        void sameAttemptAgain_changesNothing() {
            Payment payment = withAttempt("pi_1");
            payment.confirm("pi_1", T1);
            payment.pullDomainEvents();

            assertThat(payment.confirm("pi_1", T2))
                    .isEqualTo(PaymentConfirmation.ALREADY_CONFIRMED);
            assertThat(payment.getUpdatedAt()).isEqualTo(T1);
            assertThat(payment.pullDomainEvents()).isEmpty();
        }

        @Test
        void afterClose_moneyMustBeRefunded() {
            Payment payment = withAttempt("pi_1");
            payment.attemptCanceled("pi_1", T0);
            payment.close(T0);
            payment.recordAttempt(PaymentProvider.STRIPE, "pi_late", T1);

            assertThat(payment.confirm("pi_late", T2))
                    .isEqualTo(PaymentConfirmation.REFUND_REQUIRED);

            assertThat(payment.getStatus()).isEqualTo(PaymentStatus.CLOSED);
            assertThat(payment.getPaidRef()).isNull();
            assertThat(payment.findAttempt("pi_late").orElseThrow().getStatus())
                    .isEqualTo(AttemptStatus.SUCCEEDED);
            assertThat(payment.getUpdatedAt()).isEqualTo(T2);
            assertThat(payment.pullDomainEvents()).isEmpty();
        }

        @Test
        void secondAttemptPaidToo_isRefunded_notASecondSale() {
            Payment payment = withAttempt("pi_1");
            payment.recordAttempt(PaymentProvider.STRIPE, "pi_2", T0);
            payment.confirm("pi_1", T1);

            assertThat(payment.confirm("pi_2", T2)).isEqualTo(PaymentConfirmation.REFUND_REQUIRED);
            assertThat(payment.getPaidRef()).isEqualTo("pi_1");
        }

        @Test
        void refundRetried_staysRefundRequired_untilRecorded() {
            // the refund call failed after the first confirm: the webhook comes again
            Payment closed = awaiting();
            closed.close(T0);
            closed.recordAttempt(PaymentProvider.STRIPE, "pi_late", T0);
            closed.confirm("pi_late", T1);

            assertThat(closed.confirm("pi_late", T2))
                    .isEqualTo(PaymentConfirmation.REFUND_REQUIRED);
        }

        @Test
        void afterTheRefund_changesNothing() {
            Payment payment = awaiting();
            payment.close(T0);
            payment.recordAttempt(PaymentProvider.STRIPE, "pi_late", T0);
            payment.confirm("pi_late", T1);
            payment.refunded("pi_late", T1);

            assertThat(payment.confirm("pi_late", T2))
                    .isEqualTo(PaymentConfirmation.ALREADY_CONFIRMED);
        }

        @Test
        void canceledAttempt_cannotSucceed() {
            Payment payment = withAttempt("pi_1");
            payment.attemptCanceled("pi_1", T1);

            assertThatThrownBy(() -> payment.confirm("pi_1", T2))
                    .isInstanceOf(InvalidPaymentTransitionException.class)
                    .hasFieldOrPropertyWithValue("from", "CANCELED")
                    .hasFieldOrPropertyWithValue("to", "SUCCEEDED");
            assertThat(payment.getStatus()).isEqualTo(PaymentStatus.AWAITING);
        }

        @Test
        void canceledAttempt_cannotSucceed_evenAfterClose() {
            Payment payment = withAttempt("pi_1");
            payment.attemptCanceled("pi_1", T1);
            payment.close(T1);

            assertThatThrownBy(() -> payment.confirm("pi_1", T2))
                    .isInstanceOf(InvalidPaymentTransitionException.class);
        }
    }

    @Nested
    class Close {

        @Test
        void withNoOpenAttempt_stopsTakingAttempts() {
            Payment payment = withAttempt("pi_1");
            payment.attemptCanceled("pi_1", T0);
            assertThat(payment.canClose()).isTrue();

            payment.close(T1);

            assertThat(payment.getStatus()).isEqualTo(PaymentStatus.CLOSED);
            assertThat(payment.getUpdatedAt()).isEqualTo(T1);
            assertThat(payment.isAcceptingAttempts()).isFalse();
            assertThat(payment.canClose()).isFalse();
        }

        @Test
        void withoutAnyAttempt_isPossible() {
            Payment payment = awaiting();

            assertThat(payment.canClose()).isTrue();
            payment.close(T1);
            assertThat(payment.getStatus()).isEqualTo(PaymentStatus.CLOSED);
        }

        @Test
        void withAnOpenAttempt_isRefused_moneyCanStillArrive() {
            Payment payment = withAttempt("pi_1");

            assertThat(payment.canClose()).isFalse();
            assertThatThrownBy(() -> payment.close(T1))
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("SS-2026-000001");
            assertThat(payment.getStatus()).isEqualTo(PaymentStatus.AWAITING);
        }

        @Test
        void afterPayment_isRefused() {
            Payment payment = withAttempt("pi_1");
            payment.confirm("pi_1", T1);

            assertThat(payment.canClose()).isFalse();
            assertThatThrownBy(() -> payment.close(T2))
                    .isInstanceOf(InvalidPaymentTransitionException.class)
                    .hasFieldOrPropertyWithValue("from", "PAID")
                    .hasFieldOrPropertyWithValue("to", "CLOSED");
        }

        @Test
        void needsTime() {
            Payment payment = awaiting();

            assertThatThrownBy(() -> payment.close(null))
                    .isInstanceOf(IllegalArgumentException.class);
        }
    }

    @Nested
    class Refunded {

        @Test
        void paidAttempt_refundsThePayment() {
            Payment payment = withAttempt("pi_1");
            payment.confirm("pi_1", T1);

            payment.refunded("pi_1", T2);

            assertThat(payment.getStatus()).isEqualTo(PaymentStatus.REFUNDED);
            assertThat(payment.getPaidRef()).isEqualTo("pi_1");
            assertThat(payment.getUpdatedAt()).isEqualTo(T2);
            PaymentAttempt attempt = payment.findAttempt("pi_1").orElseThrow();
            assertThat(attempt.getStatus()).isEqualTo(AttemptStatus.REFUNDED);
            assertThat(attempt.getUpdatedAt()).isEqualTo(T2);
        }

        @Test
        void lateAttempt_leavesThePaymentClosed() {
            Payment payment = awaiting();
            payment.close(T0);
            payment.recordAttempt(PaymentProvider.STRIPE, "pi_late", T0);
            payment.confirm("pi_late", T1);

            payment.refunded("pi_late", T2);

            assertThat(payment.getStatus()).isEqualTo(PaymentStatus.CLOSED);
            assertThat(payment.findAttempt("pi_late").orElseThrow().getStatus())
                    .isEqualTo(AttemptStatus.REFUNDED);
        }

        @Test
        void secondPaidAttempt_leavesThePaymentPaid() {
            Payment payment = withAttempt("pi_1");
            payment.recordAttempt(PaymentProvider.STRIPE, "pi_2", T0);
            payment.confirm("pi_1", T1);
            payment.confirm("pi_2", T1);

            payment.refunded("pi_2", T2);

            assertThat(payment.getStatus()).isEqualTo(PaymentStatus.PAID);
        }

        @Test
        void onlyOnce_bd16() {
            Payment payment = withAttempt("pi_1");
            payment.confirm("pi_1", T1);
            payment.refunded("pi_1", T2);

            assertThatThrownBy(() -> payment.refunded("pi_1", T2))
                    .isInstanceOf(InvalidPaymentTransitionException.class)
                    .hasFieldOrPropertyWithValue("from", "REFUNDED");
        }

        @Test
        void attemptNeverPaid_cannotBeRefunded() {
            Payment payment = withAttempt("pi_1");

            assertThatThrownBy(() -> payment.refunded("pi_1", T1))
                    .isInstanceOf(InvalidPaymentTransitionException.class)
                    .hasFieldOrPropertyWithValue("from", "OPEN")
                    .hasFieldOrPropertyWithValue("to", "REFUNDED");
        }

        @Test
        void paidRefOnAPaymentThatIsNoLongerPaid_isRefused() {
            Payment payment =
                    Payment.builder()
                            .id(UUID.randomUUID())
                            .orderId(ORDER)
                            .orderNumber("SS-2026-000001")
                            .amount(AMOUNT)
                            .status(PaymentStatus.CLOSED)
                            .paidRef("pi_1")
                            .attempts(
                                    java.util.List.of(
                                            PaymentAttempt.builder()
                                                    .id(UUID.randomUUID())
                                                    .position(1)
                                                    .provider(PaymentProvider.STRIPE)
                                                    .providerRef("pi_1")
                                                    .status(AttemptStatus.SUCCEEDED)
                                                    .createdAt(T0)
                                                    .updatedAt(T0)
                                                    .build()))
                            .createdAt(T0)
                            .updatedAt(T0)
                            .build();

            assertThatThrownBy(() -> payment.refunded("pi_1", T1))
                    .isInstanceOf(InvalidPaymentTransitionException.class)
                    .hasFieldOrPropertyWithValue("from", "CLOSED")
                    .hasFieldOrPropertyWithValue("to", "REFUNDED");
        }
    }

    /** ORD-09, M4 plan D-8: the refund is written down first, the provider is called later. */
    @Nested
    class RequestRefund {

        private Payment paid() {
            Payment payment = withAttempt("pi_1");
            payment.confirm("pi_1", T1);
            return payment;
        }

        @Test
        void paid_owesARefund_untilTheProviderHasPaidItBack() {
            Payment payment = paid();
            assertThat(payment.isRefundPending()).isFalse();

            payment.requestRefund(T2);

            assertThat(payment.getRefundRequestedAt()).isEqualTo(T2);
            assertThat(payment.getUpdatedAt()).isEqualTo(T2);
            assertThat(payment.getStatus()).isEqualTo(PaymentStatus.PAID);
            assertThat(payment.isRefundPending()).isTrue();

            payment.refunded("pi_1", T2.plusSeconds(1));

            assertThat(payment.getStatus()).isEqualTo(PaymentStatus.REFUNDED);
            assertThat(payment.isRefundPending()).isFalse();
            assertThat(payment.getRefundRequestedAt()).isEqualTo(T2);
        }

        @Test
        void askedTwice_keepsTheFirstTime() {
            Payment payment = paid();
            payment.requestRefund(T1);

            payment.requestRefund(T2);

            assertThat(payment.getRefundRequestedAt()).isEqualTo(T1);
            assertThat(payment.getUpdatedAt()).isEqualTo(T1);
        }

        @Test
        void notPaid_hasNothingToRefund() {
            Payment closed = awaiting();
            closed.close(T1);
            Payment refunded = paid();
            refunded.refunded("pi_1", T1);

            for (Payment payment : java.util.List.of(awaiting(), closed, refunded)) {
                PaymentStatus before = payment.getStatus();
                assertThatThrownBy(() -> payment.requestRefund(T2))
                        .isInstanceOf(InvalidPaymentTransitionException.class)
                        .hasFieldOrPropertyWithValue("from", before.name())
                        .hasFieldOrPropertyWithValue("to", "REFUNDED");
                assertThat(payment.getRefundRequestedAt()).isNull();
                assertThat(payment.isRefundPending()).isFalse();
            }
        }

        @Test
        void needsTime() {
            Payment payment = paid();

            assertThatThrownBy(() -> payment.requestRefund(null))
                    .isInstanceOf(IllegalArgumentException.class);
        }
    }

    @Test
    void rehydrate_withoutAttempts_hasAnEmptyList() {
        Payment payment =
                Payment.builder()
                        .id(UUID.randomUUID())
                        .orderId(ORDER)
                        .status(PaymentStatus.AWAITING)
                        .build();

        assertThat(payment.getAttempts()).isEmpty();
        assertThat(payment.nextAttemptPosition()).isEqualTo(1);
    }
}
