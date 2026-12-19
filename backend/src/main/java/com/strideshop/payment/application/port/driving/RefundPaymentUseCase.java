package com.strideshop.payment.application.port.driving;

import java.util.UUID;

/**
 * Hoàn tiền đã yêu cầu cho một đơn qua cổng (ORD-09, ADR-0013). Gọi cổng nên bên gọi <b>không</b>
 * được đang trong transaction. Không có gì phải hoàn (chưa yêu cầu, đã hoàn xong) thì không làm gì,
 * nên gọi lại bao nhiêu lần cũng an toàn; cổng không hoàn hai lần nhờ idempotency key.
 */
public interface RefundPaymentUseCase {

    /**
     * @return {@code true} nếu tiền đã hoàn xong; {@code false} nếu cổng còn đang xử lý khoản hoàn
     *     (REV-08): vẫn còn nợ, job hỏi lại sau
     * @throws com.strideshop.payment.domain.exception.PaymentProviderUnavailableException cổng lỗi:
     *     khoản hoàn vẫn còn nợ, job thử lại sau
     */
    boolean refund(UUID orderId);
}
