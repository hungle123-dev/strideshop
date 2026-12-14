package com.strideshop.cart.application.dto;

import java.util.List;
import java.util.UUID;

/**
 * @param cappedSkuIds SKU bị cắt còn 5 vì hai giỏ cộng lại vượt giới hạn (BD-03); để báo cho khách
 */
public record MergedCartView(CartView cart, List<UUID> cappedSkuIds) {}
