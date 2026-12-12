package com.strideshop.payment.infrastructure.adapter;

import java.sql.Timestamp;
import java.time.Instant;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import com.strideshop.payment.application.port.driven.ProcessedProviderEventPort;

import lombok.RequiredArgsConstructor;

/**
 * Dedupe sự kiện cổng thanh toán bằng khóa chính (FR-CHK-08, docs/05). {@code ON CONFLICT DO
 * NOTHING}: dòng đã có thì không lỗi, chỉ trả 0 dòng. Hai lần gửi cùng lúc: lệnh thứ hai chờ
 * transaction thứ nhất (cùng khóa chính chưa commit) xong rồi mới quyết, nên chỉ một bên được xử
 * lý.
 */
@Component
@RequiredArgsConstructor
public class ProcessedProviderEventJdbcAdapter implements ProcessedProviderEventPort {

    private static final String INSERT =
            """
            INSERT INTO payment.processed_provider_event (event_id, event_type, processed_at)
            VALUES (:eventId, :eventType, :processedAt)
            ON CONFLICT (event_id) DO NOTHING
            """;

    private final JdbcClient jdbc;

    /** Bắt buộc trong transaction của bên gọi: dòng dedupe sống chết cùng việc xử lý sự kiện. */
    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public boolean markProcessed(String eventId, String eventType, Instant processedAt) {
        return jdbc.sql(INSERT)
                        .param("eventId", eventId)
                        .param("eventType", eventType)
                        .param("processedAt", Timestamp.from(processedAt))
                        .update()
                == 1;
    }
}
