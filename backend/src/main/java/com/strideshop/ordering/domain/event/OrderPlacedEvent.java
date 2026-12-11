package com.strideshop.ordering.domain.event;

import java.time.Instant;
import java.util.UUID;

import com.strideshop.common.domain.event.DomainEvent;
import com.strideshop.ordering.domain.model.PaymentMethod;

/** Đơn mới được đặt. Đơn COD cam kết giữ hàng ngay ở event này. */
public record OrderPlacedEvent(
        UUID eventId,
        Instant occurredAt,
        UUID orderId,
        String orderNumber,
        PaymentMethod paymentMethod)
        implements DomainEvent {

    public static OrderPlacedEvent of(
            UUID orderId, String orderNumber, PaymentMethod paymentMethod, Instant occurredAt) {
        return new OrderPlacedEvent(
                UUID.randomUUID(), occurredAt, orderId, orderNumber, paymentMethod);
    }
}
