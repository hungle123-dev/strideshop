package com.strideshop.catalog.infrastructure.persistence.entity;

import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import com.strideshop.common.jpa.entity.AuditEntity;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** Bảng {@code catalog.category}. Cha lưu bằng id, cây dựng ở tầng đọc (CAT-03). */
@Entity
@Table(name = "category", schema = "catalog")
@Getter
@Setter
@NoArgsConstructor
public class CategoryJpaEntity extends AuditEntity {

    @Id private UUID id;

    @Column(name = "parent_id")
    private UUID parentId;

    @Column(name = "slug", nullable = false)
    private String slug;

    @Column(name = "name", nullable = false)
    private String name;

    @Column(name = "path", nullable = false)
    private String path;

    @Column(name = "sort_order", nullable = false)
    private int sortOrder;
}
