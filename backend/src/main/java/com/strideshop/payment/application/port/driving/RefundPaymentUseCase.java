package com.strideshop.payment.application.port.driving;

import java.util.UUID;

/**
 * Hoàn tiền đã yêu cầu cho một đơn qua cổng (ORD-09, ADR-0013). Gọi cổng nên bên gọi <b>không</b>
 * được đang trong transaction. Không có gì phải hoàn (chưa yêu cầu, đã hoàn xong) thì không làm gì,
 * nên gọi lại bao nhiêu lần cũng an toàn; cổng không hoàn hai lần nhờ idempotency key.
 */
public interface RefundPaymentUseCase {

    /**
     * @throws com.strideshop.payment.domain.exception.PaymentProviderUnavailableException cổng lỗi:
     *     khoản hoàn vẫn còn nợ, job thử lại sau
     */
    void refund(UUID orderId);
}
