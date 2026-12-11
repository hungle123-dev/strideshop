package com.strideshop.ordering.domain.event;

import java.time.Instant;
import java.util.UUID;

import com.strideshop.common.domain.event.DomainEvent;
import com.strideshop.ordering.domain.model.PaymentMethod;

/**
 * Đơn mới được đặt. {@code paymentMethod} là tên của {@code PaymentMethod}; đơn COD cam kết giữ
 * hàng ngay ở event này.
 *
 * <p>Event đi ra module khác nên chỉ mang kiểu thường (UUID, String…), không mang kiểu trong {@code
 * domain.model} (docs/14 §2).
 */
public record OrderPlacedEvent(
        UUID eventId, Instant occurredAt, UUID orderId, String orderNumber, String paymentMethod)
        implements DomainEvent {

    public static OrderPlacedEvent of(
            UUID orderId, String orderNumber, PaymentMethod paymentMethod, Instant occurredAt) {
        return new OrderPlacedEvent(
                UUID.randomUUID(), occurredAt, orderId, orderNumber, paymentMethod.name());
    }
}
