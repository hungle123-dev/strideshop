package com.strideshop.inventory.infrastructure.adapter;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

import com.strideshop.inventory.application.port.driven.OverdueHoldsPort;

import lombok.RequiredArgsConstructor;

/**
 * Đúng câu đã đo ở docs/perf/reservation-expiry.md: điều kiện {@code status = 'ACTIVE'} khớp vị từ
 * của index một phần, sắp theo {@code expires_at} là thứ tự của index nên không phải sort.
 */
@Component
@RequiredArgsConstructor
public class OverdueHoldsJdbcAdapter implements OverdueHoldsPort {

    private static final String OVERDUE =
            """
            SELECT order_id FROM inventory.reservation
            WHERE status = 'ACTIVE' AND expires_at <= :now
              AND (expiry_check_after IS NULL OR expiry_check_after <= :now)
            ORDER BY expires_at
            LIMIT :limit
            """;

    private static final String DEFER =
            """
            UPDATE inventory.reservation SET expiry_check_after = :until
            WHERE order_id = :orderId AND status = 'ACTIVE'
            """;

    private final JdbcClient jdbc;

    @Override
    public List<UUID> overdueOrderIds(Instant now, int limit) {
        return jdbc.sql(OVERDUE)
                .param("now", Timestamp.from(now))
                .param("limit", limit)
                .query(UUID.class)
                .list();
    }

    /**
     * Không tăng {@code version}: cột này không thuộc aggregate {@code Reservation}, chỉ là lịch
     * của job; nhả hay trừ kho chạy song song không phải xung đột với nó.
     */
    @Override
    public boolean defer(UUID orderId, Instant until) {
        return jdbc.sql(DEFER)
                        .param("until", Timestamp.from(until))
                        .param("orderId", orderId)
                        .update()
                > 0;
    }
}
