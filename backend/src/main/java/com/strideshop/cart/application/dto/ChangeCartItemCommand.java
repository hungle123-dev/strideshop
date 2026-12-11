package com.strideshop.cart.application.dto;

import java.util.UUID;

/** Đặt lại số lượng một dòng; {@code cartId} {@code null} nghĩa là khách chưa có giỏ. */
public record ChangeCartItemCommand(UUID cartId, UUID skuId, int quantity) {}
