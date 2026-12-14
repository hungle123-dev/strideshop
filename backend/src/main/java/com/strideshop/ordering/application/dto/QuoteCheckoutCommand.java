package com.strideshop.ordering.application.dto;

import java.util.UUID;

import com.strideshop.ordering.domain.model.ShippingMethod;

/**
 * @param customerId tài khoản đang đăng nhập, được miễn phí giao hàng (FR-CHK-10); {@code null} với
 *     khách vãng lai
 * @param cartId giỏ của khách, lấy từ {@code CartQueryUseCase.findId}; {@code null} khi chưa có
 */
public record QuoteCheckoutCommand(UUID customerId, UUID cartId, ShippingMethod shippingMethod) {}
