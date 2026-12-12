package com.strideshop.ordering.application.port.driven;

import java.util.UUID;

import com.strideshop.common.domain.model.Money;
import com.strideshop.ordering.application.dto.PaymentIntentView;
import com.strideshop.ordering.domain.model.OrderNumber;

/**
 * Cổng thanh toán thẻ (M3 plan D-4): Stripe khi có key, cổng giả khi không. Luôn được gọi <b>ngoài
 * transaction</b> của DB (G4.06): chờ mạng không được giữ khóa hay connection.
 */
public interface PaymentGatewayPort {

    /**
     * Tạo PaymentIntent thu {@code amount} cho đơn. Gọi lại với cùng {@code orderId} thì cổng trả
     * lại đúng PaymentIntent cũ (idempotency key của cổng là id đơn).
     *
     * @throws com.strideshop.ordering.domain.exception.PaymentProviderUnavailableException cổng lỗi
     *     hoặc không trả lời
     */
    PaymentIntentView createPaymentIntent(UUID orderId, OrderNumber orderNumber, Money amount);

    /**
     * Đọc lại PaymentIntent đã tạo (lấy {@code clientSecret}, server không lưu).
     *
     * @throws com.strideshop.ordering.domain.exception.PaymentProviderUnavailableException cổng lỗi
     *     hoặc không trả lời
     */
    PaymentIntentView retrievePaymentIntent(OrderNumber orderNumber, String providerRef);

    /**
     * Hoàn toàn bộ số tiền đã thu của PaymentIntent (BD-11, BD-16). Gọi lại cho cùng {@code
     * providerRef} không hoàn lần hai (idempotency key của cổng suy từ {@code providerRef}).
     *
     * @throws com.strideshop.ordering.domain.exception.PaymentProviderUnavailableException cổng lỗi
     *     hoặc không trả lời
     */
    void refundPaymentIntent(OrderNumber orderNumber, String providerRef);
}
