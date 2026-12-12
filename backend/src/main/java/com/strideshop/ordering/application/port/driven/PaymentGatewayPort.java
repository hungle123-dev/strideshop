package com.strideshop.ordering.application.port.driven;

import java.util.UUID;

import com.strideshop.common.domain.model.Money;
import com.strideshop.ordering.application.dto.PaymentIntentView;
import com.strideshop.ordering.domain.model.OrderNumber;

/** Cổng thanh toán thẻ (M3 plan D-4): Stripe khi có key, cổng giả khi không. */
public interface PaymentGatewayPort {

    /**
     * Tạo PaymentIntent thu {@code amount} cho đơn. Gọi lại với cùng {@code orderId} thì cổng trả
     * lại đúng PaymentIntent cũ (idempotency key của cổng là id đơn).
     *
     * @throws IllegalStateException cổng lỗi hoặc không trả lời; đơn không được tạo
     */
    PaymentIntentView createPaymentIntent(UUID orderId, OrderNumber orderNumber, Money amount);
}
