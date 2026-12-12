package com.strideshop.payment.application.port.driving;

import java.util.UUID;

import com.strideshop.payment.application.dto.PaymentClosing;

/**
 * Đơn kết thúc trước khi trả: thanh toán thôi nhận lần thử (ADR-0012). Bắt buộc chạy trong
 * transaction đóng đơn của bên gọi, để hai bên cùng commit hoặc cùng rollback.
 */
public interface ClosePaymentUseCase {

    /**
     * @return {@link PaymentClosing#CLOSED} khi đóng được; {@link PaymentClosing#ATTEMPT_OPEN} hay
     *     {@link PaymentClosing#PAID} thì bên gọi không được đóng đơn
     */
    PaymentClosing close(UUID orderId);
}
