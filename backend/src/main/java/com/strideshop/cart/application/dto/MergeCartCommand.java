package com.strideshop.cart.application.dto;

import java.util.UUID;

/**
 * @param guestCartId giỏ dùng lúc chưa đăng nhập (cookie {@code cart_id}); {@code null} khi không
 *     có
 */
public record MergeCartCommand(UUID customerId, UUID guestCartId) {}
