package com.strideshop.ordering.application.dto;

import java.util.UUID;

import com.strideshop.common.domain.model.Email;
import com.strideshop.common.domain.model.Money;
import com.strideshop.ordering.domain.model.PaymentMethod;
import com.strideshop.ordering.domain.model.ShippingAddress;
import com.strideshop.ordering.domain.model.ShippingMethod;

/**
 * Đặt đơn từ giỏ hiện tại (FR-CHK-01). Không có dòng hàng hay giá: server lấy từ giỏ và tự tính
 * (FR-CHK-09).
 *
 * @param customerId tài khoản đang đăng nhập; {@code null} với khách vãng lai
 * @param cartId giỏ của khách, lấy từ {@code CartQueryUseCase.findId}; {@code null} khi chưa có
 * @param expectedTotal tổng tiền khách đã thấy (BD-12): chỉ để so, không dùng để tính
 * @param expectedCartVersion phiên bản giỏ của báo giá khách đã thấy (REV-07, B-3)
 */
public record PlaceOrderCommand(
        UUID customerId,
        UUID cartId,
        Email email,
        ShippingAddress shippingAddress,
        ShippingMethod shippingMethod,
        PaymentMethod paymentMethod,
        Money expectedTotal,
        long expectedCartVersion) {}
