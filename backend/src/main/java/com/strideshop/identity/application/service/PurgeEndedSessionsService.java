package com.strideshop.identity.application.service;

import java.time.Duration;
import java.time.Instant;

import org.springframework.stereotype.Service;

import com.strideshop.identity.application.port.driven.EndedSessionPort;
import com.strideshop.identity.application.port.driving.PurgeEndedSessionsUseCase;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Dọn phiên đã chết (CART-06, TD-20). Phiên <b>còn sống</b> giữ mọi token, kể cả token đã dùng:
 * token cũ quay lại là dấu hiệu bị đánh cắp, phải nhận ra được để thu hồi cả phiên (ADR-0003).
 * Phiên đã kết thúc thì token của nó không đổi được nữa, giữ thêm 30 ngày để còn tra khi cần rồi
 * xóa.
 *
 * <p>Mỗi lô một câu {@code DELETE} tự commit. Không có phiên nào mà "xóa không được" (không bảng
 * nào khác trỏ vào session), nên lô lỗi là lỗi của cả DB: dừng, lần chạy sau làm tiếp, không đọc
 * lại cùng một lô mãi.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class PurgeEndedSessionsService implements PurgeEndedSessionsUseCase {

    static final Duration RETENTION = Duration.ofDays(30);

    private final EndedSessionPort sessions;

    @Override
    public int purge(Instant now, int batchSize, int maxBatches) {
        Instant before = now.minus(RETENTION);
        int deleted = 0;
        for (int batch = 0; batch < maxBatches; batch++) {
            int removed;
            try {
                removed = sessions.deleteEndedBefore(before, batchSize);
            } catch (RuntimeException e) {
                log.warn("session.cleanup.batch.failed deletedSoFar={}", deleted, e);
                break;
            }
            deleted += removed;
            if (removed < batchSize) {
                break;
            }
        }
        if (deleted > 0) {
            log.info("session.cleanup.run before={} deleted={}", before, deleted);
        }
        return deleted;
    }
}
