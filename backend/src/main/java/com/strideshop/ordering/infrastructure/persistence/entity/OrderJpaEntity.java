package com.strideshop.ordering.infrastructure.persistence.entity;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OrderColumn;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import com.strideshop.ordering.domain.model.OrderStatus;
import com.strideshop.ordering.domain.model.PaymentMethod;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Bảng {@code ordering.orders}; dòng hàng ở {@code order_line}, lịch sử ở {@code
 * order_status_history}, cả hai theo cột {@code position}. Địa chỉ là cột phẳng {@code ship_*}.
 */
@Entity
@Table(name = "orders", schema = "ordering")
@Getter
@Setter
@NoArgsConstructor
public class OrderJpaEntity {

    @Id private UUID id;

    /** Webhook và job hết hạn cùng đổi một đơn: lần ghi sau báo lỗi thay vì đè. */
    @Version private Long version;

    @Column(name = "order_number", nullable = false, updatable = false)
    private String orderNumber;

    @Column(name = "customer_id", updatable = false)
    private UUID customerId;

    @Column(name = "cart_id", updatable = false)
    private UUID cartId;

    @Column(name = "cart_version", updatable = false)
    private Long cartVersion;

    @Column(name = "email", nullable = false, updatable = false)
    private String email;

    @Column(name = "ship_full_name", nullable = false)
    private String shipFullName;

    @Column(name = "ship_phone", nullable = false)
    private String shipPhone;

    @Column(name = "ship_line1", nullable = false)
    private String shipLine1;

    @Column(name = "ship_line2", nullable = false)
    private String shipLine2;

    @Column(name = "ship_ward", nullable = false)
    private String shipWard;

    @Column(name = "ship_district", nullable = false)
    private String shipDistrict;

    @Column(name = "ship_province", nullable = false)
    private String shipProvince;

    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(name = "currency", nullable = false, length = 3)
    private String currency;

    @Column(name = "subtotal", nullable = false)
    private long subtotal;

    @Column(name = "discount", nullable = false)
    private long discount;

    @Column(name = "shipping_fee", nullable = false)
    private long shippingFee;

    @Column(name = "total", nullable = false)
    private long total;

    @Enumerated(EnumType.STRING)
    @Column(name = "payment_method", nullable = false, updatable = false)
    private PaymentMethod paymentMethod;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false)
    private OrderStatus status;

    @Column(name = "payment_ref")
    private String paymentRef;

    @Column(name = "tracking_no")
    private String trackingNo;

    @Column(name = "refund_required", nullable = false)
    private boolean refundRequired;

    @Column(name = "placed_at", nullable = false, updatable = false)
    private Instant placedAt;

    @Column(name = "delivered_at")
    private Instant deliveredAt;

    /** SHA-256 của token cookie {@code order_access} (M3 plan D-10). */
    @Column(name = "access_token_hash", updatable = false)
    private String accessTokenHash;

    @ElementCollection
    @CollectionTable(
            name = "order_line",
            schema = "ordering",
            joinColumns = @JoinColumn(name = "order_id"))
    @OrderColumn(name = "position")
    private List<OrderLineJpaEmbeddable> lines = new ArrayList<>();

    @ElementCollection
    @CollectionTable(
            name = "order_status_history",
            schema = "ordering",
            joinColumns = @JoinColumn(name = "order_id"))
    @OrderColumn(name = "position")
    private List<StatusChangeJpaEmbeddable> history = new ArrayList<>();
}
