package com.strideshop.ordering.domain.event;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

import com.strideshop.common.domain.event.DomainEvent;
import com.strideshop.ordering.domain.model.OrderStatus;

/**
 * Đơn bị huỷ. {@code previousStatus} (tên của {@code OrderStatus}) cho inventory biết cần release
 * ({@code PENDING_PAYMENT}) hay nhập lại kho ({@code PAID}, {@code CONFIRMED_COD}).
 *
 * <p>Event đi ra module khác nên chỉ mang kiểu thường (UUID, String…), không mang kiểu trong {@code
 * domain.model} (docs/14 §2).
 *
 * @param quantities số lượng của đơn theo SKU
 */
public record OrderCancelledEvent(
        UUID eventId,
        Instant occurredAt,
        UUID orderId,
        String previousStatus,
        Map<UUID, Integer> quantities,
        boolean refundRequired)
        implements DomainEvent {

    public static OrderCancelledEvent of(
            UUID orderId,
            OrderStatus previousStatus,
            Map<UUID, Integer> quantities,
            boolean refundRequired,
            Instant occurredAt) {
        return new OrderCancelledEvent(
                UUID.randomUUID(),
                occurredAt,
                orderId,
                previousStatus.name(),
                quantities,
                refundRequired);
    }

    /** Đơn còn chờ trả tiền thì hàng mới chỉ được giữ, chưa bán. */
    public boolean wasSold() {
        return !OrderStatus.PENDING_PAYMENT.name().equals(previousStatus);
    }
}
