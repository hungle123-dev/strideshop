package com.strideshop.payment.infrastructure.adapter;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

import com.strideshop.payment.application.port.driven.LateRefundsPort;

import lombok.RequiredArgsConstructor;

/**
 * Bảng {@code payment.late_refund} (V31, V33). Chỉ giữ các khoản chưa hoàn xong nên luôn nhỏ: đọc
 * cả bảng theo {@code created_at}, không cần index ngoài khóa chính.
 */
@Component
@RequiredArgsConstructor
public class LateRefundsJdbcAdapter implements LateRefundsPort {

    private final JdbcClient jdbc;

    @Override
    public void owe(String providerRef, Instant now) {
        jdbc.sql(
                        "INSERT INTO payment.late_refund (provider_ref, created_at) VALUES (?, ?)"
                                + " ON CONFLICT DO NOTHING")
                .params(providerRef, Timestamp.from(now))
                .update();
    }

    @Override
    public void settle(String providerRef) {
        jdbc.sql("DELETE FROM payment.late_refund WHERE provider_ref = ?")
                .param(providerRef)
                .update();
    }

    @Override
    public List<Due> due(Instant now, int limit) {
        return jdbc.sql(
                        """
                        SELECT provider_ref, failures FROM payment.late_refund
                        WHERE retry_after IS NULL OR retry_after <= :now
                        ORDER BY created_at
                        LIMIT :limit
                        """)
                .param("now", Timestamp.from(now))
                .param("limit", limit)
                .query((rs, n) -> new Due(rs.getString("provider_ref"), rs.getInt("failures")))
                .list();
    }

    @Override
    public void retryLater(String providerRef, int failures, Instant retryAfter) {
        jdbc.sql(
                        "UPDATE payment.late_refund SET failures = ?, retry_after = ? WHERE"
                                + " provider_ref = ?")
                .params(failures, Timestamp.from(retryAfter), providerRef)
                .update();
    }
}
