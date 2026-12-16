package com.strideshop.cart.infrastructure.adapter;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.UUID;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

import com.strideshop.cart.application.port.driven.AbandonedCartPort;

import lombok.RequiredArgsConstructor;

/**
 * SQL viết tay cho dọn giỏ (CART-06): đọc và xóa hàng loạt, không cần dựng aggregate {@code Cart}.
 */
@Component
@RequiredArgsConstructor
public class AbandonedCartJdbcAdapter implements AbandonedCartPort {

    private final JdbcClient jdbc;

    @Override
    public List<Candidate> findGuestCartsNotChangedSince(
            Instant before, Candidate after, int limit) {
        // (updated_at, id) > (:u, :id): so sánh theo hàng, khớp thứ tự ORDER BY, nên lô sau bắt đầu
        // đúng sau giỏ cuối của lô trước kể cả khi nhiều giỏ cùng updated_at.
        String sql =
                """
                SELECT id, updated_at FROM cart.cart
                WHERE customer_id IS NULL AND updated_at < :before
                """
                        + (after == null ? "" : " AND (updated_at, id) > (:afterAt, :afterId)")
                        + " ORDER BY updated_at, id LIMIT :limit";
        JdbcClient.StatementSpec statement =
                jdbc.sql(sql).param("before", Timestamp.from(before)).param("limit", limit);
        if (after != null) {
            statement =
                    statement
                            .param("afterAt", Timestamp.from(after.updatedAt()))
                            .param("afterId", after.id());
        }
        return statement
                .query(
                        (rs, row) ->
                                new Candidate(
                                        rs.getObject("id", UUID.class),
                                        rs.getTimestamp("updated_at").toInstant()))
                .list();
    }

    @Override
    public int deleteGuestCartsNotChangedSince(Collection<UUID> cartIds, Instant before) {
        return jdbc.sql(
                        """
                        DELETE FROM cart.cart
                        WHERE id IN (:ids) AND customer_id IS NULL AND updated_at < :before
                        """)
                .param("ids", cartIds)
                .param("before", Timestamp.from(before))
                .update();
    }
}
