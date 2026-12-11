package com.strideshop.ordering.domain.event;

import java.time.Instant;
import java.util.UUID;

import com.strideshop.common.domain.event.DomainEvent;
import com.strideshop.ordering.domain.model.OrderStatus;

/**
 * Đơn bị huỷ. {@code previousStatus} (tên của {@code OrderStatus}) cho inventory biết cần release
 * ({@code PENDING_PAYMENT}) hay nhập lại kho ({@code PAID}, {@code CONFIRMED_COD}).
 *
 * <p>Event đi ra module khác nên chỉ mang kiểu thường (UUID, String…), không mang kiểu trong {@code
 * domain.model} (docs/14 §2).
 */
public record OrderCancelledEvent(
        UUID eventId,
        Instant occurredAt,
        UUID orderId,
        String previousStatus,
        boolean refundRequired)
        implements DomainEvent {

    public static OrderCancelledEvent of(
            UUID orderId, OrderStatus previousStatus, boolean refundRequired, Instant occurredAt) {
        return new OrderCancelledEvent(
                UUID.randomUUID(), occurredAt, orderId, previousStatus.name(), refundRequired);
    }
}
