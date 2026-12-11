package com.strideshop.ordering.domain.event;

import java.time.Instant;
import java.util.UUID;

import com.strideshop.common.domain.event.DomainEvent;

/** Thanh toán thẻ thành công; inventory commit phần hàng đang giữ. */
public record OrderPaidEvent(UUID eventId, Instant occurredAt, UUID orderId, String paymentRef)
        implements DomainEvent {

    public static OrderPaidEvent of(UUID orderId, String paymentRef, Instant occurredAt) {
        return new OrderPaidEvent(UUID.randomUUID(), occurredAt, orderId, paymentRef);
    }
}
