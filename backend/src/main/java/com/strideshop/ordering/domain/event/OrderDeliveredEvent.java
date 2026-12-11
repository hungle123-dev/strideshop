package com.strideshop.ordering.domain.event;

import java.time.Instant;
import java.util.UUID;

import com.strideshop.common.domain.event.DomainEvent;

/** Đơn đã giao tới khách. */
public record OrderDeliveredEvent(UUID eventId, Instant occurredAt, UUID orderId)
        implements DomainEvent {

    public static OrderDeliveredEvent of(UUID orderId, Instant occurredAt) {
        return new OrderDeliveredEvent(UUID.randomUUID(), occurredAt, orderId);
    }
}
