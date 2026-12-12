package com.strideshop.ordering.application.port.driving;

import com.strideshop.ordering.application.dto.PaymentIntentView;

/**
 * Guest xin PaymentIntent để nhập thẻ cho đơn vừa đặt (ORD-05, FR-CHK-06), bằng cookie {@code
 * order_access}. Gọi lại bao nhiêu lần cũng ra cùng một PaymentIntent (BD-14).
 */
public interface StartCardPaymentUseCase {

    /**
     * @throws com.strideshop.ordering.domain.exception.OrderNotFoundException không có đơn, sai
     *     token hoặc quá hạn xem
     * @throws com.strideshop.ordering.domain.exception.OrderNotPayableException đơn không còn chờ
     *     trả bằng thẻ
     * @throws com.strideshop.ordering.domain.exception.PaymentProviderUnavailableException cổng
     *     lỗi; thử lại được
     */
    PaymentIntentView start(String orderNumber, String accessToken);
}
