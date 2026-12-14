package com.strideshop.ordering.domain.event;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

import com.strideshop.common.domain.event.DomainEvent;
import com.strideshop.ordering.domain.model.PaymentMethod;

/**
 * Đơn mới được đặt. {@code paymentMethod} là tên của {@code PaymentMethod}. Đơn COD là chắc chắn
 * ngay khi đặt nên sau commit: bỏ hàng đã mua khỏi giỏ {@code cartId} (D-6) và gửi xác nhận
 * (BD-13); đơn thẻ chờ {@link OrderPaidEvent}.
 *
 * <p>Event đi ra module khác nên chỉ mang kiểu thường (UUID, String…), không mang kiểu trong {@code
 * domain.model} (docs/14 §2).
 *
 * @param cartId giỏ đã đặt ra đơn; {@code null} khi không có giỏ (đơn dựng trong test)
 * @param quantities số lượng đã mua theo SKU
 */
public record OrderPlacedEvent(
        UUID eventId,
        Instant occurredAt,
        UUID orderId,
        String orderNumber,
        UUID cartId,
        Map<UUID, Integer> quantities,
        String paymentMethod)
        implements DomainEvent {

    public static OrderPlacedEvent of(
            UUID orderId,
            String orderNumber,
            UUID cartId,
            Map<UUID, Integer> quantities,
            PaymentMethod paymentMethod,
            Instant occurredAt) {
        return new OrderPlacedEvent(
                UUID.randomUUID(),
                occurredAt,
                orderId,
                orderNumber,
                cartId,
                quantities,
                paymentMethod.name());
    }

    public boolean isCashOnDelivery() {
        return PaymentMethod.COD.name().equals(paymentMethod);
    }
}
