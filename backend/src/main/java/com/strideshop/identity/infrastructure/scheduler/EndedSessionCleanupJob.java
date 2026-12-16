package com.strideshop.identity.infrastructure.scheduler;

import java.time.Clock;
import java.time.Instant;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import com.strideshop.identity.application.port.driving.PurgeEndedSessionsUseCase;

import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;

/** Mỗi đêm xóa phiên đăng nhập đã kết thúc quá 30 ngày (CART-06, TD-20). */
@Component
public class EndedSessionCleanupJob {

    private final PurgeEndedSessionsUseCase purgeEndedSessions;
    private final Clock clock;
    private final int batchSize;
    private final int maxBatches;

    public EndedSessionCleanupJob(
            PurgeEndedSessionsUseCase purgeEndedSessions,
            Clock clock,
            @Value("${strideshop.identity.session-cleanup.batch-size:500}") int batchSize,
            @Value("${strideshop.identity.session-cleanup.max-batches:200}") int maxBatches) {
        this.purgeEndedSessions = purgeEndedSessions;
        this.clock = clock;
        this.batchSize = batchSize;
        this.maxBatches = maxBatches;
    }

    @Scheduled(cron = "${strideshop.identity.session-cleanup.cron:0 43 20 * * *}", zone = "UTC")
    @SchedulerLock(name = "ended-session-cleanup", lockAtMostFor = "PT30M")
    // Integer, không phải int: instance khác đang giữ khóa thì ShedLock không chạy và trả null, nên
    // nó từ chối khóa method trả kiểu nguyên thủy (LockingNotSupportedException).
    public Integer run() {
        return purgeEndedSessions.purge(Instant.now(clock), batchSize, maxBatches);
    }
}
