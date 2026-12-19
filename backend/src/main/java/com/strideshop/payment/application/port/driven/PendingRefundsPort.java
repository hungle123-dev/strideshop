package com.strideshop.payment.application.port.driven;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** Các khoản hoàn còn nợ của đơn đã hủy, dùng index một phần {@code ix_payment_refund_pending}. */
public interface PendingRefundsPort {

    /**
     * Một khoản còn nợ.
     *
     * @param failures số lượt job đã thử mà chưa hoàn xong
     */
    record Due(UUID orderId, int failures) {}

    /**
     * Đơn có thanh toán {@code PAID} đã yêu cầu hoàn và đã tới lượt thử ({@link #retryLater}), yêu
     * cầu cũ nhất trước.
     */
    List<Due> due(Instant now, int limit);

    /** Lượt này chưa hoàn xong: chưa thử lại trước {@code retryAfter} (PAY-01, TD-23). */
    void retryLater(UUID orderId, int failures, Instant retryAfter);
}
