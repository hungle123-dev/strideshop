package com.strideshop.payment.application.port.driven;

import java.time.Instant;
import java.util.List;

/**
 * Nợ hoàn tiền của tiền về muộn (REV-08): lần thử thu được tiền khi thanh toán đã hết nhận. Ghi
 * trong transaction biết tin tiền về, xóa trong transaction ghi hoàn xong; job hoàn tiền đọc lại,
 * nên khoản hoàn không còn phụ thuộc cổng gửi lại webhook.
 */
public interface LateRefundsPort {

    /**
     * Một khoản còn nợ.
     *
     * @param failures số lượt job đã thử mà chưa hoàn xong
     */
    record Due(String providerRef, int failures) {}

    /** Ghi nợ cho lần thử {@code providerRef}; đã ghi rồi thì thôi. */
    void owe(String providerRef, Instant now);

    /** Đã hoàn xong; không còn nợ thì thôi. */
    void settle(String providerRef);

    /** Các lần thử còn nợ hoàn đã tới lượt thử ({@link #retryLater}), nợ cũ nhất trước. */
    List<Due> due(Instant now, int limit);

    /** Lượt này chưa hoàn xong: chưa thử lại trước {@code retryAfter} (PAY-01, TD-23). */
    void retryLater(String providerRef, int failures, Instant retryAfter);
}
