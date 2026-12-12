package com.strideshop.payment.application.port.driving;

import java.util.UUID;

import com.strideshop.payment.application.dto.PaymentAttemptView;

/**
 * Khách bắt đầu trả tiền cho đơn (FR-CHK-06). Còn lần thử đang chờ thì trả lại lần đó (BD-14),
 * không thì nhờ cổng tạo lần mới. Gọi cổng nên bên gọi <b>không</b> được đang trong transaction
 * (G4.06).
 */
public interface StartPaymentAttemptUseCase {

    /**
     * @throws com.strideshop.payment.domain.exception.PaymentClosedException thanh toán đã hết nhận
     * @throws com.strideshop.payment.domain.exception.PaymentProviderUnavailableException cổng lỗi;
     *     thử lại được
     */
    PaymentAttemptView start(UUID orderId);
}
