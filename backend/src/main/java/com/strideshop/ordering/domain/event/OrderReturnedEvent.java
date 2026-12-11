package com.strideshop.ordering.domain.event;

import java.time.Instant;
import java.util.UUID;

import com.strideshop.common.domain.event.DomainEvent;

/** Đã nhận lại hàng trả; inventory nhập lại kho, payment hoàn tiền. */
public record OrderReturnedEvent(UUID eventId, Instant occurredAt, UUID orderId)
        implements DomainEvent {

    public static OrderReturnedEvent of(UUID orderId, Instant occurredAt) {
        return new OrderReturnedEvent(UUID.randomUUID(), occurredAt, orderId);
    }
}
