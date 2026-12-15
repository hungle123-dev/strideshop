package com.strideshop.payment.infrastructure.adapter;

import java.util.List;
import java.util.UUID;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

import com.strideshop.payment.application.port.driven.PendingRefundsPort;

import lombok.RequiredArgsConstructor;

/**
 * Đúng câu đã đo ở docs/perf/refund-retry.md: điều kiện khớp vị từ của index một phần {@code
 * ix_payment_refund_pending}, sắp theo cột của index nên không phải sort.
 */
@Component
@RequiredArgsConstructor
public class PendingRefundsJdbcAdapter implements PendingRefundsPort {

    private static final String PENDING =
            """
            SELECT order_id FROM payment.payment
            WHERE status = 'PAID' AND refund_requested_at IS NOT NULL
            ORDER BY refund_requested_at
            LIMIT :limit
            """;

    private final JdbcClient jdbc;

    @Override
    public List<UUID> pendingRefundOrderIds(int limit) {
        return jdbc.sql(PENDING).param("limit", limit).query(UUID.class).list();
    }
}
