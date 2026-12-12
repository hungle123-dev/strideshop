package com.strideshop.common.job;

import java.time.Clock;
import java.time.Instant;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import com.strideshop.common.web.idempotency.IdempotencyFilter;
import com.strideshop.common.web.idempotency.IdempotencyStore;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;

/**
 * Mỗi giờ xóa {@code Idempotency-Key} quá 24 giờ (M3 plan D-3, FR-CHK-05). Không xóa thì bảng chỉ
 * lớn lên; {@code claim} tự xóa key quá hạn của chính nó nhưng key không ai gửi lại thì ở mãi.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class IdempotencyKeyCleanupJob {

    private final IdempotencyStore store;
    private final Clock clock;

    @Scheduled(cron = "${strideshop.idempotency.cleanup-cron:0 17 * * * *}", zone = "UTC")
    @SchedulerLock(name = "idempotency-key-cleanup", lockAtMostFor = "PT10M")
    public void run() {
        Instant before = Instant.now(clock).minus(IdempotencyFilter.RETENTION);
        int deleted = store.deleteCreatedBefore(before);
        if (deleted > 0) {
            log.info("idempotency.cleanup deleted={} before={}", deleted, before);
        }
    }
}
