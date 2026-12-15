package com.strideshop.payment.infrastructure.adapter;

import java.util.Currency;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.strideshop.common.domain.model.Money;
import com.strideshop.payment.application.port.driven.PaymentRepositoryPort;
import com.strideshop.payment.domain.model.Payment;
import com.strideshop.payment.domain.model.PaymentAttempt;
import com.strideshop.payment.infrastructure.persistence.entity.PaymentAttemptJpaEntity;
import com.strideshop.payment.infrastructure.persistence.entity.PaymentJpaEntity;
import com.strideshop.payment.infrastructure.persistence.repository.PaymentJpaRepository;

import lombok.RequiredArgsConstructor;

/** Lưu và dựng lại {@link Payment} cùng các lần thử; tự map entity ↔ domain (docs/14). */
@Component
@RequiredArgsConstructor
public class PaymentPersistenceAdapter implements PaymentRepositoryPort {

    private final PaymentJpaRepository payments;

    @Override
    @Transactional
    public Payment save(Payment payment) {
        PaymentJpaEntity entity =
                payments.findById(payment.getId()).orElseGet(PaymentJpaEntity::new);
        if (entity.getId() == null) {
            entity.setId(payment.getId());
            entity.setOrderId(payment.getOrderId());
            entity.setOrderNumber(payment.getOrderNumber());
            entity.setCurrency(payment.getAmount().currency().getCurrencyCode());
            entity.setAmount(payment.getAmount().amountMinor());
            entity.setCreatedAt(payment.getCreatedAt());
        }
        entity.setStatus(payment.getStatus());
        entity.setPaidRef(payment.getPaidRef());
        entity.setRefundRequestedAt(payment.getRefundRequestedAt());
        entity.setUpdatedAt(payment.getUpdatedAt());

        Map<UUID, PaymentAttemptJpaEntity> stored =
                entity.getAttempts().stream()
                        .collect(
                                Collectors.toMap(
                                        PaymentAttemptJpaEntity::getId, Function.identity()));
        for (PaymentAttempt attempt : payment.getAttempts()) {
            PaymentAttemptJpaEntity row = stored.get(attempt.getId());
            if (row == null) {
                row = new PaymentAttemptJpaEntity();
                row.setId(attempt.getId());
                row.setPosition(attempt.getPosition());
                row.setProvider(attempt.getProvider());
                row.setProviderRef(attempt.getProviderRef());
                row.setCreatedAt(attempt.getCreatedAt());
                entity.getAttempts().add(row);
            }
            row.setStatus(attempt.getStatus());
            row.setUpdatedAt(attempt.getUpdatedAt());
        }
        // flush now: a concurrent writer fails here (version, uk_payment_attempt_position) as an
        // exception the caller can tell apart, not at commit
        return toDomain(payments.saveAndFlush(entity));
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<Payment> findByOrderId(UUID orderId) {
        return payments.findByOrderId(orderId).map(PaymentPersistenceAdapter::toDomain);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<Payment> findByProviderRef(String providerRef) {
        return payments.findByProviderRef(providerRef).map(PaymentPersistenceAdapter::toDomain);
    }

    private static Payment toDomain(PaymentJpaEntity entity) {
        return Payment.builder()
                .id(entity.getId())
                .orderId(entity.getOrderId())
                .orderNumber(entity.getOrderNumber())
                .amount(
                        Money.ofMinor(
                                entity.getAmount(), Currency.getInstance(entity.getCurrency())))
                .status(entity.getStatus())
                .paidRef(entity.getPaidRef())
                .refundRequestedAt(entity.getRefundRequestedAt())
                .attempts(
                        entity.getAttempts().stream()
                                .map(PaymentPersistenceAdapter::toDomain)
                                .toList())
                .createdAt(entity.getCreatedAt())
                .updatedAt(entity.getUpdatedAt())
                .build();
    }

    private static PaymentAttempt toDomain(PaymentAttemptJpaEntity row) {
        return PaymentAttempt.builder()
                .id(row.getId())
                .position(row.getPosition())
                .provider(row.getProvider())
                .providerRef(row.getProviderRef())
                .status(row.getStatus())
                .createdAt(row.getCreatedAt())
                .updatedAt(row.getUpdatedAt())
                .build();
    }
}
