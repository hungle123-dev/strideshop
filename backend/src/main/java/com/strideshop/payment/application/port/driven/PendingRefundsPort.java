package com.strideshop.payment.application.port.driven;

import java.util.List;
import java.util.UUID;

/** Truy vấn các khoản hoàn còn nợ, dùng index một phần {@code ix_payment_refund_pending}. */
public interface PendingRefundsPort {

    /** Đơn có thanh toán {@code PAID} đã yêu cầu hoàn, yêu cầu cũ nhất trước. */
    List<UUID> pendingRefundOrderIds(int limit);
}
