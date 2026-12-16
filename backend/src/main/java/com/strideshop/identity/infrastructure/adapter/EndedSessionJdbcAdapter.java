package com.strideshop.identity.infrastructure.adapter;

import java.sql.Timestamp;
import java.time.Instant;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

import com.strideshop.identity.application.port.driven.EndedSessionPort;

import lombok.RequiredArgsConstructor;

/**
 * Xóa phiên theo lô bằng SQL (CART-06): không dựng aggregate cho hàng nghìn dòng sắp xóa.
 *
 * <p>Phiên kết thúc lúc sớm hơn giữa {@code revoked_at} (đăng xuất, bị thu hồi) và {@code
 * expires_at}. Chọn lô quét cả bảng {@code session} (vài chục ms với 100 nghìn phiên, mỗi đêm một
 * lần): index trên {@code expires_at} làm chậm mọi lần đổi token, vì cột đó đổi theo. Xóa token
 * theo phiên dùng {@code ix_refresh_token_session_id} (V25), xem {@code
 * docs/perf/session-cleanup.md}.
 */
@Component
@RequiredArgsConstructor
public class EndedSessionJdbcAdapter implements EndedSessionPort {

    private final JdbcClient jdbc;

    @Override
    public int deleteEndedBefore(Instant before, int limit) {
        return jdbc.sql(
                        """
                        DELETE FROM identity.session WHERE id IN (
                          SELECT id FROM identity.session
                          WHERE LEAST(expires_at, COALESCE(revoked_at, expires_at)) < :before
                          LIMIT :limit)
                        """)
                .param("before", Timestamp.from(before))
                .param("limit", limit)
                .update();
    }
}
