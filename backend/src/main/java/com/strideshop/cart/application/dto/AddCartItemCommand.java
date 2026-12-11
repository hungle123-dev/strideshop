package com.strideshop.cart.application.dto;

import java.util.UUID;

/**
 * @param cartId giỏ từ cookie; {@code null} khi khách chưa có giỏ
 */
public record AddCartItemCommand(UUID cartId, UUID skuId, int quantity) {}
