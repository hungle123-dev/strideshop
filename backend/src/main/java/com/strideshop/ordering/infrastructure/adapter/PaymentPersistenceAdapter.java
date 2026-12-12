package com.strideshop.ordering.infrastructure.adapter;

import java.util.Currency;

import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.strideshop.common.domain.model.Money;
import com.strideshop.ordering.application.port.driven.PaymentRepositoryPort;
import com.strideshop.ordering.domain.model.Payment;
import com.strideshop.ordering.infrastructure.persistence.entity.PaymentJpaEntity;
import com.strideshop.ordering.infrastructure.persistence.repository.PaymentJpaRepository;

import lombok.RequiredArgsConstructor;

/** Lưu và dựng lại {@link Payment}; tự map entity ↔ domain như {@link OrderPersistenceAdapter}. */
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
            entity.setProvider(payment.getProvider());
            entity.setProviderRef(payment.getProviderRef());
            entity.setCurrency(payment.getAmount().currency().getCurrencyCode());
            entity.setAmount(payment.getAmount().amountMinor());
            entity.setCreatedAt(payment.getCreatedAt());
        }
        entity.setStatus(payment.getStatus());
        entity.setUpdatedAt(payment.getUpdatedAt());
        return toDomain(payments.save(entity));
    }

    private static Payment toDomain(PaymentJpaEntity entity) {
        return Payment.builder()
                .id(entity.getId())
                .orderId(entity.getOrderId())
                .provider(entity.getProvider())
                .providerRef(entity.getProviderRef())
                .amount(
                        Money.ofMinor(
                                entity.getAmount(), Currency.getInstance(entity.getCurrency())))
                .status(entity.getStatus())
                .createdAt(entity.getCreatedAt())
                .updatedAt(entity.getUpdatedAt())
                .build();
    }
}
