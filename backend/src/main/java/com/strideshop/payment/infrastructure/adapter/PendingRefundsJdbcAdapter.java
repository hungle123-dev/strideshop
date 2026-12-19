package com.strideshop.payment.infrastructure.adapter;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

import com.strideshop.payment.application.port.driven.PendingRefundsPort;

import lombok.RequiredArgsConstructor;

/**
 * Câu đã đo ở docs/perf/refund-retry.md: điều kiện khớp vị từ của index một phần {@code
 * ix_payment_refund_pending}, sắp theo cột của index nên không phải sort. Index chỉ chứa vài khoản
 * còn nợ, nên lọc thêm {@code refund_retry_after} (V33) không cần index riêng.
 */
@Component
@RequiredArgsConstructor
public class PendingRefundsJdbcAdapter implements PendingRefundsPort {

    private static final String DUE =
            """
            SELECT order_id, refund_failures FROM payment.payment
            WHERE status = 'PAID' AND refund_requested_at IS NOT NULL
              AND (refund_retry_after IS NULL OR refund_retry_after <= :now)
            ORDER BY refund_requested_at
            LIMIT :limit
            """;

    private final JdbcClient jdbc;

    @Override
    public List<Due> due(Instant now, int limit) {
        return jdbc.sql(DUE)
                .param("now", Timestamp.from(now))
                .param("limit", limit)
                .query(
                        (rs, n) ->
                                new Due(
                                        rs.getObject("order_id", UUID.class),
                                        rs.getInt("refund_failures")))
                .list();
    }

    /** Không đụng {@code version}: chỉ là lịch của job, không phải trạng thái của thanh toán. */
    @Override
    public void retryLater(UUID orderId, int failures, Instant retryAfter) {
        jdbc.sql(
                        "UPDATE payment.payment SET refund_failures = ?, refund_retry_after = ?"
                                + " WHERE order_id = ?")
                .params(failures, Timestamp.from(retryAfter), orderId)
                .update();
    }
}
