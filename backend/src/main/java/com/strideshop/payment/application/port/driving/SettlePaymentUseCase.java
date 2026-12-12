package com.strideshop.payment.application.port.driving;

import java.util.UUID;

import com.strideshop.payment.application.dto.PaymentSettlement;

/**
 * Trước khi đóng một đơn đang chờ tiền (hết hạn, bị thay): hỏi cổng từng lần thử còn mở, hủy lần
 * còn chờ khách (BD-09, BD-10, ADR-0010). Tiền đã về thì ghi nhận như webhook. Gọi cổng nên bên gọi
 * <b>không</b> được đang trong transaction.
 */
public interface SettlePaymentUseCase {

    PaymentSettlement settle(UUID orderId);
}
