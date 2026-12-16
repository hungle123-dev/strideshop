package com.strideshop.catalog.domain.model;

import java.util.Map;
import java.util.UUID;

/** Phần admin sửa được của một {@link Product}, không gồm trạng thái và colorway. */
public record ProductDetails(
        String name,
        String description,
        ProductLine line,
        Gender gender,
        UUID categoryId,
        Map<String, String> attributes,
        boolean promotionExcluded) {}
