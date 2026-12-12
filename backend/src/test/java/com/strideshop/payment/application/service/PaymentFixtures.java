package com.strideshop.payment.application.service;

import java.time.Instant;
import java.util.Currency;
import java.util.UUID;

import com.strideshop.common.domain.model.Money;
import com.strideshop.payment.domain.model.Payment;
import com.strideshop.payment.domain.model.PaymentProvider;

/** Thanh toán dùng chung cho test service của payment. */
final class PaymentFixtures {

    static final Instant NOW = Instant.parse("2026-12-12T10:20:00Z");
    static final UUID ORDER = UUID.fromString("0a000000-0000-4000-8000-000000000009");
    static final String NUMBER = "SS-2026-000009";
    static final Money AMOUNT = Money.ofMinor(930_000, Currency.getInstance("VND"));

    private PaymentFixtures() {}

    static Payment awaiting() {
        return Payment.open(ORDER, NUMBER, AMOUNT, NOW.minusSeconds(20 * 60));
    }

    static Payment withOpenAttempt(String ref) {
        Payment payment = awaiting();
        payment.recordAttempt(PaymentProvider.FAKE, ref, NOW.minusSeconds(19 * 60));
        return payment;
    }
}
