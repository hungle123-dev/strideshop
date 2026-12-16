package com.strideshop.catalog.infrastructure.persistence.entity;

import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import com.strideshop.catalog.domain.model.Gender;
import com.strideshop.catalog.domain.model.ProductLine;
import com.strideshop.catalog.domain.model.ProductStatus;
import com.strideshop.common.jpa.entity.AuditEntity;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** Bảng {@code catalog.product}. {@code avg_rating}, {@code review_count} để M6 (review). */
@Entity
@Table(name = "product", schema = "catalog")
@Getter
@Setter
@NoArgsConstructor
public class ProductJpaEntity extends AuditEntity {

    @Id private UUID id;

    /** {@code null} = bản ghi mới, Spring Data gọi persist thay vì merge. */
    @Version private Long version;

    @Column(name = "slug", nullable = false)
    private String slug;

    @Column(name = "name", nullable = false)
    private String name;

    @Column(name = "description")
    private String description;

    @Enumerated(EnumType.STRING)
    @Column(name = "line", nullable = false)
    private ProductLine line;

    @Enumerated(EnumType.STRING)
    @Column(name = "gender", nullable = false)
    private Gender gender;

    @Column(name = "category_id", nullable = false)
    private UUID categoryId;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "attributes", nullable = false)
    private Map<String, String> attributes = new LinkedHashMap<>();

    @Column(name = "promotion_excluded", nullable = false)
    private boolean promotionExcluded;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false)
    private ProductStatus status;

    @Column(name = "released_at")
    private Instant releasedAt;

    /**
     * Admin sửa gần nhất; chỉ {@code ProductJpaRepository.claim} ghi. {@code null}: chưa ai sửa.
     */
    @Column(name = "updated_by")
    private UUID updatedBy;

    @OneToMany(mappedBy = "product", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("sortOrder")
    private List<ColorwayJpaEntity> colorways = new ArrayList<>();
}
