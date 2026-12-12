package com.strideshop.payment.infrastructure.persistence.entity;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import com.strideshop.payment.domain.model.AttemptStatus;
import com.strideshop.payment.domain.model.PaymentProvider;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** Bảng {@code payment.payment_attempt} (V14): một dòng cho mỗi lần khách trả ở cổng. */
@Entity
@Table(name = "payment_attempt", schema = "payment")
@Getter
@Setter
@NoArgsConstructor
public class PaymentAttemptJpaEntity {

    @Id private UUID id;

    @Column(name = "position", nullable = false, updatable = false)
    private int position;

    @Enumerated(EnumType.STRING)
    @Column(name = "provider", nullable = false, updatable = false)
    private PaymentProvider provider;

    @Column(name = "provider_ref", nullable = false, updatable = false)
    private String providerRef;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false)
    private AttemptStatus status;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;
}
