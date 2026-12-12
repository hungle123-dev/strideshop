package com.strideshop.payment.domain.event;

import java.time.Instant;
import java.util.UUID;

import com.strideshop.common.domain.event.DomainEvent;

/**
 * Đơn {@code orderId} đã được trả bằng lần thử {@code providerRef}. Ordering nghe <b>đồng bộ</b>,
 * trong cùng transaction: đơn {@code PAID} và trừ kho cùng commit với thanh toán (ADR-0012). Lỗi ở
 * đó thì rollback cả hai, cổng gửi lại sự kiện.
 */
public record PaymentSucceededEvent(
        UUID eventId, Instant occurredAt, UUID paymentId, UUID orderId, String providerRef)
        implements DomainEvent {

    public static PaymentSucceededEvent of(
            UUID paymentId, UUID orderId, String providerRef, Instant occurredAt) {
        return new PaymentSucceededEvent(
                UUID.randomUUID(), occurredAt, paymentId, orderId, providerRef);
    }
}
