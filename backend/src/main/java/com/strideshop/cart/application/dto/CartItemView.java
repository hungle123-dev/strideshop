package com.strideshop.cart.application.dto;

import java.util.UUID;

/** Một dòng giỏ chưa ghép catalog: chỉ SKU và số lượng, cho checkout tự định giá (ORD-02). */
public record CartItemView(UUID skuId, int quantity) {}
