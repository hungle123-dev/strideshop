package com.strideshop.devseed.application.dto;

import java.math.BigDecimal;
import java.util.Map;
import java.util.UUID;

import com.strideshop.catalog.domain.model.Product;

/**
 * Một sản phẩm seed: aggregate dựng qua domain, kèm các số liệu domain không giữ nhưng PLP cần
 * ({@code avg_rating}, {@code review_count}, {@code sold_count}) và tồn kho ban đầu từng SKU.
 */
public record SeedProduct(
        Product product,
        BigDecimal avgRating,
        int reviewCount,
        Map<UUID, Integer> soldCountByColorway,
        Map<UUID, Integer> onHandBySku) {}
