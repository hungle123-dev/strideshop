package com.strideshop.ordering.application.port.driving;

import java.util.UUID;

/**
 * Thanh toán của đơn đã thành công (FR-CHK-07): đơn {@code PAID}, trừ kho. Gọi trong transaction
 * ghi nhận thanh toán của module payment (ADR-0012), để đơn và tiền cùng commit.
 */
public interface MarkOrderPaidUseCase {

    void markPaid(UUID orderId, String paymentRef);
}
