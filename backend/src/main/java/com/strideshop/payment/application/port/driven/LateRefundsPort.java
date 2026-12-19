package com.strideshop.payment.application.port.driven;

import java.time.Instant;
import java.util.List;

/**
 * Nợ hoàn tiền của tiền về muộn (REV-08): lần thử thu được tiền khi thanh toán đã hết nhận. Ghi
 * trong transaction biết tin tiền về, xóa trong transaction ghi hoàn xong; job hoàn tiền đọc lại,
 * nên khoản hoàn không còn phụ thuộc cổng gửi lại webhook.
 */
public interface LateRefundsPort {

    /** Ghi nợ cho lần thử {@code providerRef}; đã ghi rồi thì thôi. */
    void owe(String providerRef, Instant now);

    /** Đã hoàn xong; không còn nợ thì thôi. */
    void settle(String providerRef);

    /** Các lần thử còn nợ hoàn, nợ cũ nhất trước. */
    List<String> owed(int limit);
}
