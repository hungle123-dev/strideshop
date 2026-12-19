package com.strideshop.cart.infrastructure.persistence.entity;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OrderColumn;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import org.hibernate.annotations.CreationTimestamp;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** Bảng {@code cart.cart}; các dòng ở {@code cart.cart_line}, thứ tự theo cột {@code position}. */
@Entity
@Table(name = "cart", schema = "cart")
@Getter
@Setter
@NoArgsConstructor
public class CartJpaEntity {

    @Id private UUID id;

    /** Hai tab cùng sửa một giỏ: lần ghi sau báo lỗi thay vì đè mất thay đổi của lần trước. */
    @Version private Long version;

    @Column(name = "customer_id")
    private UUID customerId;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    /** Đơn chưa trả vừa đưa hàng về giỏ, để báo khách (REV-08, V32). */
    @Column(name = "restored_from")
    private String restoredFrom;

    @Column(name = "restored_capped", nullable = false)
    private boolean restoredCapped;

    @ElementCollection
    @CollectionTable(
            name = "cart_line",
            schema = "cart",
            joinColumns = @JoinColumn(name = "cart_id"))
    @OrderColumn(name = "position")
    private List<CartLineJpaEmbeddable> lines = new ArrayList<>();
}
