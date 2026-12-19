package com.strideshop.ordering.domain.event;

import java.time.Instant;
import java.util.UUID;

import com.strideshop.common.domain.event.DomainEvent;

/**
 * Đơn đã giao cho đơn vị vận chuyển (ORD-10). Mang mã vận đơn của lúc gửi (NOTI-01, D-5): email
 * không phải đọc lại đơn để biết.
 */
public record OrderShippedEvent(UUID eventId, Instant occurredAt, UUID orderId, String trackingNo)
        implements DomainEvent {

    public static OrderShippedEvent of(UUID orderId, String trackingNo, Instant occurredAt) {
        return new OrderShippedEvent(UUID.randomUUID(), occurredAt, orderId, trackingNo);
    }
}
