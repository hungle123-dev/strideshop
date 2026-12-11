package com.strideshop.inventory.infrastructure.persistence.entity;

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
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import com.strideshop.inventory.domain.model.ReservationStatus;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Bảng {@code inventory.reservation}; các dòng ở {@code inventory.reservation_line}. Dòng không đổi
 * sau khi tạo, chỉ {@code status} đổi (commit/release).
 */
@Entity
@Table(name = "reservation", schema = "inventory")
@Getter
@Setter
@NoArgsConstructor
public class ReservationJpaEntity {

    @Id private UUID id;

    /** Job hết hạn và webhook cùng đổi một lượt giữ: lần ghi sau báo lỗi thay vì đè. */
    @Version private Long version;

    @Column(name = "order_id", nullable = false, updatable = false)
    private UUID orderId;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false)
    private ReservationStatus status;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "expires_at", nullable = false, updatable = false)
    private Instant expiresAt;

    @ElementCollection
    @CollectionTable(
            name = "reservation_line",
            schema = "inventory",
            joinColumns = @JoinColumn(name = "reservation_id"))
    private List<ReservationLineJpaEmbeddable> lines = new ArrayList<>();
}
