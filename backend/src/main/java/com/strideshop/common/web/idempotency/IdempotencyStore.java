package com.strideshop.common.web.idempotency;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import org.springframework.jdbc.core.simple.JdbcClient;

import lombok.RequiredArgsConstructor;

/**
 * Bảng {@code common.idempotency_key} (V7). Gọi từ filter thì mỗi method là <b>một câu lệnh tự
 * commit</b>: khóa vừa giành phải hiện ra ngay cho request trùng đang chạy song song. Riêng {@link
 * #complete} còn được gọi trong transaction đặt đơn ({@link IdempotentResponseRecorder}).
 */
@RequiredArgsConstructor
public class IdempotencyStore {

    private final JdbcClient jdbc;

    /**
     * Giành khóa cho lần xử lý này. Khóa cũ hơn {@code expiredBefore} coi như không còn (FR-CHK-05:
     * 24 giờ) nên bị xóa trước.
     *
     * @return {@code true} nếu request này là người giữ khóa và được xử lý; {@code false} nếu đã có
     *     request khác giữ (đang chạy hoặc đã xong) — xem {@link #find}
     */
    public boolean claim(
            UUID key,
            String endpoint,
            String requestHash,
            Instant now,
            Instant expiredBefore,
            Instant abandonedBefore) {
        // Key quá hạn nhớ, hoặc kẹt IN_PROGRESS quá lâu (REV-08): app chết giữa chừng thì không ai
        // bỏ khóa. Đơn thành công ghi DONE trong chính transaction của đơn (TD-14), nên khóa còn
        // IN_PROGRESS tức là chưa có đơn nào: giành lại không ra đơn thứ hai.
        jdbc.sql(
                        "DELETE FROM common.idempotency_key WHERE idempotency_key = ? AND endpoint"
                                + " = ? AND (created_at < ? OR (status = 'IN_PROGRESS' AND"
                                + " created_at < ?))")
                .params(
                        key,
                        endpoint,
                        Timestamp.from(expiredBefore),
                        Timestamp.from(abandonedBefore))
                .update();
        int inserted =
                jdbc.sql(
                                "INSERT INTO common.idempotency_key (idempotency_key, endpoint,"
                                        + " request_hash, status, created_at) VALUES (?, ?, ?,"
                                        + " 'IN_PROGRESS', ?) ON CONFLICT DO NOTHING")
                        .params(key, endpoint, requestHash, Timestamp.from(now))
                        .update();
        return inserted == 1;
    }

    public Optional<IdempotencyRecord> find(UUID key, String endpoint) {
        return jdbc.sql(
                        "SELECT request_hash, status, response_status, response_content_type,"
                            + " response_location, response_body, response_set_cookie FROM"
                            + " common.idempotency_key WHERE idempotency_key = ? AND endpoint = ?")
                .params(key, endpoint)
                .query(
                        (rs, n) ->
                                new IdempotencyRecord(
                                        rs.getString("request_hash"),
                                        "DONE".equals(rs.getString("status")),
                                        rs.getObject("response_status", Integer.class),
                                        rs.getString("response_content_type"),
                                        rs.getString("response_location"),
                                        rs.getString("response_body"),
                                        rs.getString("response_set_cookie")))
                .optional();
    }

    /**
     * Lưu response để lần gửi lại nhận đúng response này. Khóa đã {@code DONE} thì giữ nguyên.
     *
     * @param setCookie các {@code Set-Cookie}, mỗi dòng một cookie; {@code null} khi không có
     */
    public void complete(
            UUID key,
            String endpoint,
            int status,
            String contentType,
            String location,
            String body,
            String setCookie,
            Instant now) {
        jdbc.sql(
                        "UPDATE common.idempotency_key SET status = 'DONE', response_status = ?,"
                                + " response_content_type = ?, response_location = ?,"
                                + " response_body = ?, response_set_cookie = ?, completed_at = ?"
                                + " WHERE idempotency_key = ? AND endpoint = ? AND status ="
                                + " 'IN_PROGRESS'")
                .params(
                        status,
                        contentType,
                        location,
                        body,
                        setCookie,
                        Timestamp.from(now),
                        key,
                        endpoint)
                .update();
    }

    /**
     * Lỗi phía server: bỏ khóa để client gửi lại cùng key được xử lý lại từ đầu. Khóa đã {@code
     * DONE} thì không bỏ: đơn đã commit, lỗi xảy ra sau đó; bỏ khóa là lần gửi lại ra đơn thứ hai.
     */
    public void release(UUID key, String endpoint) {
        jdbc.sql(
                        "DELETE FROM common.idempotency_key WHERE idempotency_key = ? AND endpoint"
                                + " = ? AND status = 'IN_PROGRESS'")
                .params(key, endpoint)
                .update();
    }

    /**
     * Xóa mọi key tạo trước {@code createdBefore} (D-3), kể cả key kẹt {@code IN_PROGRESS} vì
     * server chết giữa chừng.
     *
     * @return số key đã xóa
     */
    public int deleteCreatedBefore(Instant createdBefore) {
        return jdbc.sql("DELETE FROM common.idempotency_key WHERE created_at < ?")
                .params(Timestamp.from(createdBefore))
                .update();
    }
}
