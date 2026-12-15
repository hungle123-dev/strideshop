package com.strideshop.ordering.infrastructure.persistence.entity;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;

import com.strideshop.ordering.domain.model.OrderStatus;

import lombok.AllArgsConstructor;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** Một dòng {@code ordering.order_status_history} (FR-ORD-03); chỉ thêm, không sửa. */
@Embeddable
@Getter
@NoArgsConstructor
@AllArgsConstructor
@EqualsAndHashCode
public class StatusChangeJpaEmbeddable {

    /** {@code null} ở dòng đầu tiên (đơn vừa đặt). */
    @Enumerated(EnumType.STRING)
    @Column(name = "from_status")
    private OrderStatus fromStatus;

    @Enumerated(EnumType.STRING)
    @Column(name = "to_status", nullable = false)
    private OrderStatus toStatus;

    @Column(name = "changed_at", nullable = false)
    private Instant changedAt;

    @Column(name = "note", nullable = false)
    private String note;

    /** Tài khoản đã đổi trạng thái; {@code null} với hệ thống và guest (ORD-10). */
    @Column(name = "changed_by")
    private UUID changedBy;
}
