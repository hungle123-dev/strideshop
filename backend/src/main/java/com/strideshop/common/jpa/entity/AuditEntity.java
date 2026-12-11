package com.strideshop.common.jpa.entity;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.MappedSuperclass;

import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import lombok.Getter;

/**
 * Cột thời gian chung của bảng có {@code created_at}/{@code updated_at}. Id không nằm ở đây vì
 * domain tự sinh {@code UUID}, mỗi entity tự khai báo {@code @Id}.
 */
@Getter
@MappedSuperclass
public abstract class AuditEntity {

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;
}
