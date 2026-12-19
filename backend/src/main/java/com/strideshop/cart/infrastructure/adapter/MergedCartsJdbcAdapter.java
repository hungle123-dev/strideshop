package com.strideshop.cart.infrastructure.adapter;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

import com.strideshop.cart.application.port.driven.MergedCartsPort;

import lombok.RequiredArgsConstructor;

/** Bảng {@code cart.merged_cart} (V32): tra theo khóa chính, xóa theo lô cùng job dọn giỏ. */
@Component
@RequiredArgsConstructor
public class MergedCartsJdbcAdapter implements MergedCartsPort {

    private final JdbcClient jdbc;

    @Override
    public void record(UUID guestCartId, UUID customerId, Instant now) {
        jdbc.sql(
                        "INSERT INTO cart.merged_cart (guest_cart_id, customer_id, merged_at)"
                                + " VALUES (?, ?, ?) ON CONFLICT DO NOTHING")
                .params(guestCartId, customerId, Timestamp.from(now))
                .update();
    }

    @Override
    public Optional<UUID> customerOf(UUID guestCartId) {
        return jdbc.sql("SELECT customer_id FROM cart.merged_cart WHERE guest_cart_id = ?")
                .param(guestCartId)
                .query(UUID.class)
                .optional();
    }

    @Override
    public int purge(Instant before) {
        return jdbc.sql("DELETE FROM cart.merged_cart WHERE merged_at < ?")
                .param(Timestamp.from(before))
                .update();
    }
}
