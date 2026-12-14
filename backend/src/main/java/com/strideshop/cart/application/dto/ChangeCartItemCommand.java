package com.strideshop.cart.application.dto;

import java.util.UUID;

/** Đặt lại số lượng một dòng. */
public record ChangeCartItemCommand(CartOwner owner, UUID skuId, int quantity) {}
