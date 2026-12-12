package com.strideshop.ordering.domain.model;

import java.time.Instant;
import java.util.UUID;

import com.strideshop.common.domain.model.AggregateRoot;
import com.strideshop.common.domain.model.Money;
import com.strideshop.common.domain.util.Preconditions;

import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * Một lần thu tiền thẻ của đơn (FR-CHK-06). Mỗi đơn thẻ có đúng một {@code Payment}, trỏ tới một
 * PaymentIntent ở cổng ({@link #providerRef}); khách nhập lại thẻ khác thì vẫn là PaymentIntent đó.
 *
 * <p>Bất biến: số tiền dương, bằng tổng tiền của đơn lúc tạo.
 */
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Payment extends AggregateRoot<UUID> {

    private UUID id;
    private UUID orderId;
    private PaymentProvider provider;

    /** Id PaymentIntent ở cổng, ví dụ {@code pi_3Q...}; webhook (ORD-06) tìm lại theo id này. */
    private String providerRef;

    private Money amount;
    private PaymentStatus status;
    private Instant createdAt;
    private Instant updatedAt;

    @Builder
    private static Payment rehydrate(
            UUID id,
            UUID orderId,
            PaymentProvider provider,
            String providerRef,
            Money amount,
            PaymentStatus status,
            Instant createdAt,
            Instant updatedAt) {
        Payment payment = new Payment();
        payment.id = id;
        payment.orderId = orderId;
        payment.provider = provider;
        payment.providerRef = providerRef;
        payment.amount = amount;
        payment.status = status;
        payment.createdAt = createdAt;
        payment.updatedAt = updatedAt;
        return payment;
    }

    /** Cổng vừa tạo PaymentIntent cho đơn: chờ khách trả. */
    public static Payment start(
            UUID orderId, PaymentProvider provider, String providerRef, Money amount, Instant now) {
        Preconditions.requireNonNull(orderId, "orderId");
        Preconditions.requireNonNull(provider, "provider");
        String ref = Preconditions.requireNotBlank(providerRef, "providerRef").strip();
        Preconditions.requireNonNull(amount, "amount");
        Preconditions.requireNonNull(now, "now");
        if (amount.amountMinor() <= 0) {
            throw new IllegalArgumentException("amount must be positive: " + amount);
        }
        return Payment.builder()
                .id(UUID.randomUUID())
                .orderId(orderId)
                .provider(provider)
                .providerRef(ref)
                .amount(amount)
                .status(PaymentStatus.PENDING)
                .createdAt(now)
                .updatedAt(now)
                .build();
    }
}
