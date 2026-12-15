package com.strideshop.payment.infrastructure.scheduler;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import com.strideshop.payment.application.port.driving.RetryPendingRefundsUseCase;
import com.strideshop.payment.application.port.driving.RetryPendingRefundsUseCase.RefundRun;

import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;

/**
 * Mỗi phút hoàn các khoản còn nợ sau khi huỷ đơn (ORD-09, M4 plan D-8). Việc thật ở {@link
 * RetryPendingRefundsUseCase}; lớp này chỉ hẹn giờ và giành khóa, như {@code ReservationExpiryJob}.
 */
@Component
public class RefundRetryJob {

    private final RetryPendingRefundsUseCase retryPendingRefunds;
    private final int batchSize;

    public RefundRetryJob(
            RetryPendingRefundsUseCase retryPendingRefunds,
            @Value("${strideshop.payment.refund-retry.batch-size:50}") int batchSize) {
        this.retryPendingRefunds = retryPendingRefunds;
        this.batchSize = batchSize;
    }

    @Scheduled(
            fixedDelayString = "${strideshop.payment.refund-retry.interval:PT1M}",
            initialDelayString = "${strideshop.payment.refund-retry.interval:PT1M}")
    @SchedulerLock(name = "refund-retry", lockAtMostFor = "PT5M", lockAtLeastFor = "PT10S")
    public RefundRun run() {
        return retryPendingRefunds.retryPending(batchSize);
    }
}
