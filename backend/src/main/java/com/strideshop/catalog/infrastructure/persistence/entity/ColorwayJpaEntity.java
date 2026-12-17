package com.strideshop.catalog.infrastructure.persistence.entity;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import jakarta.persistence.CascadeType;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.OrderColumn;
import jakarta.persistence.Table;

import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import com.strideshop.catalog.domain.model.Badge;
import com.strideshop.common.jpa.entity.AuditEntity;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Bảng {@code catalog.colorway}, kèm {@code colorway_image} và {@code colorway_badge}. {@code
 * sold_count} do {@code ColorwaySalesJdbcAdapter} cộng, không map ở đây.
 */
@Entity
@Table(name = "colorway", schema = "catalog")
@Getter
@Setter
@NoArgsConstructor
public class ColorwayJpaEntity extends AuditEntity {

    @Id private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "product_id", nullable = false)
    private ProductJpaEntity product;

    @Column(name = "code", nullable = false)
    private String code;

    @Column(name = "color_name", nullable = false)
    private String colorName;

    @JdbcTypeCode(SqlTypes.ARRAY)
    @Column(name = "color_families", nullable = false)
    private List<String> colorFamilies = new ArrayList<>();

    @Column(name = "list_price", nullable = false)
    private long listPrice;

    @Column(name = "sale_price")
    private Long salePrice;

    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(name = "currency", nullable = false, length = 3)
    private String currency;

    /** Thứ tự colorway trong sản phẩm, lấy từ vị trí trong danh sách của domain. */
    @Column(name = "sort_order", nullable = false)
    private int sortOrder;

    @Column(name = "hidden", nullable = false)
    private boolean hidden;

    @ElementCollection
    @CollectionTable(
            name = "colorway_image",
            schema = "catalog",
            joinColumns = @JoinColumn(name = "colorway_id"))
    @OrderColumn(name = "position")
    @Column(name = "url", nullable = false)
    private List<String> images = new ArrayList<>();

    @ElementCollection
    @CollectionTable(
            name = "colorway_badge",
            schema = "catalog",
            joinColumns = @JoinColumn(name = "colorway_id"))
    @Enumerated(EnumType.STRING)
    @Column(name = "badge", nullable = false)
    private Set<Badge> badges = EnumSet.noneOf(Badge.class);

    @OneToMany(mappedBy = "colorway", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("sizeOrder")
    private List<SkuJpaEntity> skus = new ArrayList<>();
}
