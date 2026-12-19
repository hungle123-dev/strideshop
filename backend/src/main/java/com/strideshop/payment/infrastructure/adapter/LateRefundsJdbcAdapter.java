package com.strideshop.payment.infrastructure.adapter;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

import com.strideshop.payment.application.port.driven.LateRefundsPort;

import lombok.RequiredArgsConstructor;

/**
 * Bảng {@code payment.late_refund} (V31). Chỉ giữ các khoản chưa hoàn xong nên luôn nhỏ: đọc cả
 * bảng theo {@code created_at}, không cần index ngoài khóa chính.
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
    public List<String> owed(int limit) {
        return jdbc.sql(
                        "SELECT provider_ref FROM payment.late_refund ORDER BY created_at LIMIT"
                                + " :limit")
                .param("limit", limit)
                .query(String.class)
                .list();
    }
}
