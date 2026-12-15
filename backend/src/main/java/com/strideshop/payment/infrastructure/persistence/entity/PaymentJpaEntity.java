package com.strideshop.payment.infrastructure.persistence.entity;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import com.strideshop.payment.domain.model.PaymentStatus;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** Bảng {@code payment.payment} (V14): một dòng cho mỗi đơn trả trực tuyến. */
@Entity
@Table(name = "payment", schema = "payment")
@Getter
@Setter
@NoArgsConstructor
public class PaymentJpaEntity {

    @Id private UUID id;

    /**
     * Webhook, job hết hạn và khách cùng đổi một thanh toán: lần ghi sau báo lỗi thay vì đè. Danh
     * sách lần thử do bảng này sở hữu (không {@code mappedBy}), nên thêm lần thử cũng tăng version.
     */
    @Version private Long version;

    @Column(name = "order_id", nullable = false, updatable = false)
    private UUID orderId;

    @Column(name = "order_number", nullable = false, updatable = false)
    private String orderNumber;

    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(name = "currency", nullable = false, length = 3, updatable = false)
    private String currency;

    @Column(name = "amount", nullable = false, updatable = false)
    private long amount;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false)
    private PaymentStatus status;

    @Column(name = "paid_ref")
    private String paidRef;

    @Column(name = "refund_requested_at")
    private Instant refundRequestedAt;

    @OneToMany(cascade = CascadeType.ALL, orphanRemoval = true)
    @JoinColumn(name = "payment_id", nullable = false, updatable = false)
    @OrderBy("position")
    private List<PaymentAttemptJpaEntity> attempts = new ArrayList<>();

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;
}
