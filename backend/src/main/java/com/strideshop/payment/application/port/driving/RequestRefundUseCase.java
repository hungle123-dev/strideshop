package com.strideshop.payment.application.port.driving;

import java.util.UUID;

/**
 * Ghi lại là đơn đã trả phải được hoàn tiền (ORD-09, M4 plan D-8, ADR-0013). Chỉ ghi, không gọi
 * cổng; bắt buộc chạy trong transaction huỷ đơn của bên gọi, để huỷ đơn và nợ hoàn tiền cùng commit
 * hoặc cùng rollback. Sau commit, bên gọi nhờ {@link RefundPaymentUseCase} hoàn ngay.
 */
public interface RequestRefundUseCase {

    /**
     * @throws com.strideshop.payment.domain.exception.InvalidPaymentTransitionException khi thanh
     *     toán chưa trả hoặc đã hoàn
     * @throws IllegalStateException khi đơn không có thanh toán trực tuyến
     */
    void requestRefund(UUID orderId);
}
