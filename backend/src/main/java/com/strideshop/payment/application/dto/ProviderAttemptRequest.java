package com.strideshop.payment.application.dto;

import java.util.UUID;

import com.strideshop.common.domain.model.Money;

/**
 * Nhờ cổng tạo một lần thử.
 *
 * @param idempotencyKey {@code <paymentId>-<thứ tự lần thử>}: gọi lại (mạng lỗi, hai request song
 *     song) ra cùng một lần thử ở cổng
 */
public record ProviderAttemptRequest(
        String idempotencyKey, UUID orderId, String orderNumber, Money amount) {}
