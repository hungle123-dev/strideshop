package com.strideshop.common.messaging.outbox;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import lombok.RequiredArgsConstructor;

/** SQL của {@code common.outbox_event} và {@code common.processed_event} (V29). */
@Repository
@RequiredArgsConstructor
class OutboxStore {

    private final JdbcClient jdbc;

    void append(UUID id, String type, String payload, String requestId, Instant now) {
        jdbc.sql(
                        """
                        INSERT INTO common.outbox_event
                          (id, event_type, payload, request_id, created_at, next_attempt_at)
                        VALUES (?, ?, ?::jsonb, ?, ?, ?)
                        """)
                .params(id, type, payload, requestId, Timestamp.from(now), Timestamp.from(now))
                .update();
    }

    /**
     * Lấy và khóa một sự kiện tới hạn. Khóa giữ tới hết transaction của người gọi:
     *
     * <ul>
     *   <li>{@code SKIP LOCKED}: instance khác đang giao sự kiện này thì bỏ qua, lấy sự kiện kế
     *       tiếp, không đứng chờ.
     *   <li>App chết giữa chừng thì kết nối đứt, PostgreSQL tự nhả khóa, dòng vẫn chưa đánh dấu nên
     *       được lấy lại ngay.
     * </ul>
     */
    Optional<OutboxEvent> lockNextDue(Instant now) {
        return jdbc.sql(
                        """
                        SELECT id, event_type, payload, request_id, attempts
                        FROM common.outbox_event
                        WHERE published_at IS NULL AND failed_at IS NULL AND next_attempt_at <= ?
                        ORDER BY next_attempt_at
                        LIMIT 1
                        FOR UPDATE SKIP LOCKED
                        """)
                .param(Timestamp.from(now))
                .query(
                        (rs, n) ->
                                new OutboxEvent(
                                        rs.getObject("id", UUID.class),
                                        rs.getString("event_type"),
                                        rs.getString("payload"),
                                        rs.getString("request_id"),
                                        rs.getInt("attempts")))
                .optional();
    }

    void markPublished(UUID id, Instant now) {
        jdbc.sql(
                        "UPDATE common.outbox_event SET published_at = ?, last_error = NULL"
                                + " WHERE id = ?")
                .params(Timestamp.from(now), id)
                .update();
    }

    void retryAt(UUID id, int attempts, Instant nextAttemptAt, String error) {
        jdbc.sql(
                        "UPDATE common.outbox_event SET attempts = ?, next_attempt_at = ?,"
                                + " last_error = ? WHERE id = ?")
                .params(attempts, Timestamp.from(nextAttemptAt), error, id)
                .update();
    }

    void giveUp(UUID id, int attempts, Instant now, String error) {
        jdbc.sql(
                        "UPDATE common.outbox_event SET attempts = ?, failed_at = ?, last_error = ?"
                                + " WHERE id = ?")
                .params(attempts, Timestamp.from(now), error, id)
                .update();
    }

    /**
     * Ghi dấu "bên nhận này đã xử lý sự kiện này". Hai lần giao cùng lúc: câu thứ hai chờ
     * transaction thứ nhất xong rồi mới trả lời, nên không bao giờ cả hai cùng nhận {@code true}.
     *
     * @return {@code false} nếu đã xử lý từ trước
     */
    boolean markProcessed(String consumer, UUID eventId, Instant now) {
        return jdbc.sql(
                                "INSERT INTO common.processed_event (consumer, event_id,"
                                        + " processed_at) VALUES (?, ?, ?) ON CONFLICT DO NOTHING")
                        .params(consumer, eventId, Timestamp.from(now))
                        .update()
                == 1;
    }

    boolean isProcessed(String consumer, UUID eventId) {
        return jdbc.sql(
                        "SELECT EXISTS (SELECT 1 FROM common.processed_event WHERE consumer = ? AND"
                                + " event_id = ?)")
                .params(consumer, eventId)
                .query(Boolean.class)
                .single();
    }

    /** Sự kiện chờ lâu nhất được ghi lúc nào (docs/11 §2). */
    Optional<Instant> oldestWaiting() {
        return jdbc.sql(
                        "SELECT created_at FROM common.outbox_event WHERE published_at IS NULL"
                                + " AND failed_at IS NULL ORDER BY created_at LIMIT 1")
                .query((rs, n) -> rs.getTimestamp("created_at").toInstant())
                .optional();
    }

    int deletePublishedBefore(Instant before) {
        return jdbc.sql("DELETE FROM common.outbox_event WHERE published_at < ?")
                .param(Timestamp.from(before))
                .update();
    }

    /** Giữ lại dấu của sự kiện còn nằm trong outbox: chạy lại nó thì bên đã xong không làm lại. */
    int deleteProcessedBefore(Instant before) {
        return jdbc.sql(
                        """
                        DELETE FROM common.processed_event p
                        WHERE p.processed_at < ?
                          AND NOT EXISTS (SELECT 1 FROM common.outbox_event e WHERE e.id = p.event_id)
                        """)
                .param(Timestamp.from(before))
                .update();
    }
}
