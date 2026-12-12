package com.strideshop.ordering.domain.event;

import java.time.Instant;
import java.util.UUID;

import com.strideshop.common.domain.event.DomainEvent;

/**
 * Thanh toán thẻ thành công. Sau commit: xóa giỏ {@code cartId} (D-6) và gửi xác nhận đơn (BD-13).
 * Kho đã được commit ngay trong transaction đánh dấu trả tiền, không đi qua event này (TD-10).
 *
 * @param cartId giỏ đã đặt ra đơn; {@code null} với đơn đặt trước ORD-06
 */
public record OrderPaidEvent(
        UUID eventId, Instant occurredAt, UUID orderId, UUID cartId, String paymentRef)
        implements DomainEvent {

    public static OrderPaidEvent of(
            UUID orderId, UUID cartId, String paymentRef, Instant occurredAt) {
        return new OrderPaidEvent(UUID.randomUUID(), occurredAt, orderId, cartId, paymentRef);
    }
}
