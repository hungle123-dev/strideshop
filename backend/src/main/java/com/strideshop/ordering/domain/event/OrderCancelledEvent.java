package com.strideshop.ordering.domain.event;

import java.time.Instant;
import java.util.UUID;

import com.strideshop.common.domain.event.DomainEvent;
import com.strideshop.ordering.domain.model.OrderStatus;

/**
 * Đơn bị huỷ. {@code previousStatus} cho inventory biết cần release ({@code PENDING_PAYMENT}) hay
 * nhập lại kho ({@code PAID}, {@code CONFIRMED_COD}).
 */
public record OrderCancelledEvent(
        UUID eventId,
        Instant occurredAt,
        UUID orderId,
        OrderStatus previousStatus,
        boolean refundRequired)
        implements DomainEvent {

    public static OrderCancelledEvent of(
            UUID orderId, OrderStatus previousStatus, boolean refundRequired, Instant occurredAt) {
        return new OrderCancelledEvent(
                UUID.randomUUID(), occurredAt, orderId, previousStatus, refundRequired);
    }
}
