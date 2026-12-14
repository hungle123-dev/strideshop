package com.strideshop.ordering.domain.event;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

import com.strideshop.common.domain.event.DomainEvent;

/**
 * Thanh toán thẻ thành công. Sau commit: bỏ hàng đã mua khỏi giỏ {@code cartId} (D-6) và gửi xác
 * nhận đơn (BD-13). Kho đã được commit ngay trong transaction đánh dấu trả tiền, không đi qua event
 * này (TD-10).
 *
 * @param cartId giỏ đã đặt ra đơn; {@code null} với đơn đặt trước ORD-06
 * @param quantities số lượng đã mua theo SKU
 */
public record OrderPaidEvent(
        UUID eventId,
        Instant occurredAt,
        UUID orderId,
        UUID cartId,
        Map<UUID, Integer> quantities,
        String paymentRef)
        implements DomainEvent {

    public static OrderPaidEvent of(
            UUID orderId,
            UUID cartId,
            Map<UUID, Integer> quantities,
            String paymentRef,
            Instant occurredAt) {
        return new OrderPaidEvent(
                UUID.randomUUID(), occurredAt, orderId, cartId, quantities, paymentRef);
    }
}
