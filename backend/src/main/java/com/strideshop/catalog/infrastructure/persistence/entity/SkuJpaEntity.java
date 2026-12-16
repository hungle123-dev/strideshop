package com.strideshop.catalog.infrastructure.persistence.entity;

import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** Bảng {@code catalog.sku}. Không có cột thời gian nên không kế thừa {@code AuditEntity}. */
@Entity
@Table(name = "sku", schema = "catalog")
@Getter
@Setter
@NoArgsConstructor
public class SkuJpaEntity {

    @Id private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "colorway_id", nullable = false)
    private ColorwayJpaEntity colorway;

    @Column(name = "code", nullable = false)
    private String code;

    @Column(name = "size_label", nullable = false)
    private String sizeLabel;

    @Column(name = "size_order", nullable = false)
    private int sizeOrder;

    @Column(name = "hidden", nullable = false)
    private boolean hidden;
}
