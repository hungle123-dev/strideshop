package com.strideshop.catalog.domain.model;

import java.util.Set;

import com.strideshop.common.domain.model.Money;

/**
 * Phần admin sửa được của một {@link Colorway}. Luật giá và màu kiểm ở {@link Colorway}.
 *
 * @param salePrice {@code null} khi không sale
 * @param badges badge gán tay; {@link Badge#NEW} bị từ chối
 */
public record ColorwayDetails(
        String colorName,
        Set<String> colorFamilies,
        Money listPrice,
        Money salePrice,
        Set<Badge> badges) {}
