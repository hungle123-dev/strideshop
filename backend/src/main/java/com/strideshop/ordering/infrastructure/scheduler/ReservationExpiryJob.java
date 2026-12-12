package com.strideshop.ordering.infrastructure.scheduler;

import java.time.Clock;
import java.time.Instant;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import com.strideshop.ordering.application.port.driving.ExpireOverdueOrdersUseCase;
import com.strideshop.ordering.application.port.driving.ExpireOverdueOrdersUseCase.ExpiryRun;

import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;

/**
 * Mỗi phút đóng các đơn thẻ quá 15 phút chưa trả tiền (ORD-07, FR-CHK-04). Việc thật ở {@link
 * ExpireOverdueOrdersUseCase}; lớp này chỉ hẹn giờ và giành khóa.
 *
 * <p>{@code fixedDelay}: lượt sau bắt đầu một phút <i>sau khi lượt trước xong</i>, không chồng lên
 * nhau trong một instance. Khóa ShedLock cho nhiều instance; {@code lockAtLeastFor} giữ khóa thêm
 * chút sau khi xong để instance có đồng hồ hẹn lệch vài giây không chạy lại ngay.
 */
@Component
public class ReservationExpiryJob {

    private final ExpireOverdueOrdersUseCase expireOverdueOrders;
    private final Clock clock;
    private final int batchSize;

    public ReservationExpiryJob(
            ExpireOverdueOrdersUseCase expireOverdueOrders,
            Clock clock,
            @Value("${strideshop.ordering.expiry.batch-size:50}") int batchSize) {
        this.expireOverdueOrders = expireOverdueOrders;
        this.clock = clock;
        this.batchSize = batchSize;
    }

    @Scheduled(
            fixedDelayString = "${strideshop.ordering.expiry.interval:PT1M}",
            initialDelayString = "${strideshop.ordering.expiry.interval:PT1M}")
    @SchedulerLock(name = "reservation-expiry", lockAtMostFor = "PT5M", lockAtLeastFor = "PT10S")
    public ExpiryRun run() {
        return expireOverdueOrders.expireOverdue(Instant.now(clock), batchSize);
    }
}
