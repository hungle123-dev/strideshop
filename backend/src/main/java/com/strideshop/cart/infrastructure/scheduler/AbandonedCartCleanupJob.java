package com.strideshop.cart.infrastructure.scheduler;

import java.time.Clock;
import java.time.Instant;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import com.strideshop.cart.application.port.driving.PurgeAbandonedCartsUseCase;
import com.strideshop.cart.application.port.driving.PurgeAbandonedCartsUseCase.PurgeRun;

import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;

/**
 * Mỗi đêm xóa giỏ vãng lai không đổi gì quá 30 ngày (CART-06). Việc thật ở {@link
 * PurgeAbandonedCartsUseCase}; lớp này chỉ hẹn giờ và giành khóa ShedLock (nhiều instance chỉ một
 * chạy).
 */
@Component
public class AbandonedCartCleanupJob {

    private final PurgeAbandonedCartsUseCase purgeAbandonedCarts;
    private final Clock clock;
    private final int batchSize;
    private final int maxBatches;

    public AbandonedCartCleanupJob(
            PurgeAbandonedCartsUseCase purgeAbandonedCarts,
            Clock clock,
            @Value("${strideshop.cart.cleanup.batch-size:500}") int batchSize,
            @Value("${strideshop.cart.cleanup.max-batches:200}") int maxBatches) {
        this.purgeAbandonedCarts = purgeAbandonedCarts;
        this.clock = clock;
        this.batchSize = batchSize;
        this.maxBatches = maxBatches;
    }

    @Scheduled(cron = "${strideshop.cart.cleanup.cron:0 23 20 * * *}", zone = "UTC")
    @SchedulerLock(name = "abandoned-cart-cleanup", lockAtMostFor = "PT30M")
    public PurgeRun run() {
        return purgeAbandonedCarts.purge(Instant.now(clock), batchSize, maxBatches);
    }
}
