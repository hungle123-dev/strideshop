package com.strideshop.ordering.application.port.driving;

import com.strideshop.payment.application.dto.PaymentAttemptView;

/**
 * Guest xin PaymentIntent để nhập thẻ cho đơn vừa đặt (ORD-05, FR-CHK-06), bằng cookie {@code
 * order_access}. Còn lần thử mở thì gọi lại bao nhiêu lần cũng ra cùng một PaymentIntent (BD-14);
 * lần thử đã bị hủy thì tạo lần thử mới (ADR-0012).
 */
public interface StartCardPaymentUseCase {

    /**
     * @throws com.strideshop.ordering.domain.exception.OrderNotFoundException không có đơn, sai
     *     token hoặc quá hạn xem
     * @throws com.strideshop.ordering.domain.exception.OrderNotPayableException đơn không còn chờ
     *     trả bằng thẻ
     * @throws com.strideshop.payment.domain.exception.PaymentClosedException đơn vừa hết hạn hoặc
     *     bị thay giữa chừng
     * @throws com.strideshop.payment.domain.exception.PaymentProviderUnavailableException cổng lỗi;
     *     thử lại được
     */
    PaymentAttemptView start(String orderNumber, String accessToken);
}
