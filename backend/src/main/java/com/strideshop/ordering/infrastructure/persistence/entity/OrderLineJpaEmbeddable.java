package com.strideshop.ordering.infrastructure.persistence.entity;

import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

import lombok.AllArgsConstructor;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** Một dòng {@code ordering.order_line}: ảnh chụp lúc mua (FR-ORD-02), không đổi sau đó. */
@Embeddable
@Getter
@NoArgsConstructor
@AllArgsConstructor
@EqualsAndHashCode
public class OrderLineJpaEmbeddable {

    @Column(name = "sku_id", nullable = false)
    private UUID skuId;

    @Column(name = "product_name", nullable = false)
    private String productName;

    @Column(name = "color_name", nullable = false)
    private String colorName;

    @Column(name = "size_label", nullable = false)
    private String sizeLabel;

    @Column(name = "image_url", nullable = false)
    private String imageUrl;

    /** Theo {@code orders.currency}. */
    @Column(name = "unit_price", nullable = false)
    private long unitPrice;

    @Column(name = "quantity", nullable = false)
    private int quantity;
}
