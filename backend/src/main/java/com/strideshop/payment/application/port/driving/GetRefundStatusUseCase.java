package com.strideshop.payment.application.port.driving;

import java.util.UUID;

import com.strideshop.payment.application.dto.RefundStatus;

/** Tiền của đơn đã huỷ đang được hoàn hay đã hoàn xong (ORD-09), cho trang chi tiết đơn. */
public interface GetRefundStatusUseCase {

    /** {@link RefundStatus#NONE} cả khi đơn không có thanh toán trực tuyến (COD). */
    RefundStatus refundStatus(UUID orderId);
}
