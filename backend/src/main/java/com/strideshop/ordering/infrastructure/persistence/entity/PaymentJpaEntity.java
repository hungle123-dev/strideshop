package com.strideshop.ordering.infrastructure.persistence.entity;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import com.strideshop.ordering.domain.model.PaymentProvider;
import com.strideshop.ordering.domain.model.PaymentStatus;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** Bảng {@code ordering.payment} (V8): một dòng cho mỗi đơn thẻ. */
@Entity
@Table(name = "payment", schema = "ordering")
@Getter
@Setter
@NoArgsConstructor
public class PaymentJpaEntity {

    @Id private UUID id;

    /** Webhook gửi trùng hai lần cùng lúc (ORD-06): lần ghi sau báo lỗi thay vì đè. */
    @Version private Long version;

    @Column(name = "order_id", nullable = false, updatable = false)
    private UUID orderId;

    @Enumerated(EnumType.STRING)
    @Column(name = "provider", nullable = false, updatable = false)
    private PaymentProvider provider;

    @Column(name = "provider_ref", nullable = false, updatable = false)
    private String providerRef;

    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(name = "currency", nullable = false, length = 3, updatable = false)
    private String currency;

    @Column(name = "amount", nullable = false, updatable = false)
    private long amount;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false)
    private PaymentStatus status;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;
}
