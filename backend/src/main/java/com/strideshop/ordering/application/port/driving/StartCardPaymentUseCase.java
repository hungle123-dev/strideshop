package com.strideshop.ordering.application.port.driving;

import com.strideshop.ordering.application.dto.OrderViewer;
import com.strideshop.payment.application.dto.PaymentAttemptView;

/**
 * Khách xin PaymentIntent để nhập thẻ cho đơn của mình (ORD-05, FR-CHK-06). Còn lần thử mở thì gọi
 * lại bao nhiêu lần cũng ra cùng một PaymentIntent (BD-14); lần thử đã bị hủy thì tạo lần thử mới
 * (ADR-0012).
 */
public interface StartCardPaymentUseCase {

    /**
     * @throws com.strideshop.ordering.domain.exception.OrderNotFoundException không có đơn, hoặc
     *     người gọi không được mở đơn này
     * @throws com.strideshop.ordering.domain.exception.OrderNotPayableException đơn không còn chờ
     *     trả bằng thẻ
     * @throws com.strideshop.payment.domain.exception.PaymentClosedException đơn vừa hết hạn hoặc
     *     bị thay giữa chừng
     * @throws com.strideshop.payment.domain.exception.PaymentProviderUnavailableException cổng lỗi;
     *     thử lại được
     */
    PaymentAttemptView start(String orderNumber, OrderViewer viewer);
}
