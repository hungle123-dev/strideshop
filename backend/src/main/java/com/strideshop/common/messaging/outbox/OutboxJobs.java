package com.strideshop.common.messaging.outbox;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;

/** Hai việc hẹn giờ của outbox (EVT-01). */
@Slf4j
@Component
@RequiredArgsConstructor
public class OutboxJobs {

    /** Giữ sự kiện đã giao 7 ngày để còn tra khi khách hỏi. */
    static final Duration RETENTION = Duration.ofDays(7);

    /**
     * Dấu "đã xử lý" sống lâu hơn sự kiện (REV-07, A-5): một tin có thể có hai bản (bản sao sang
     * phòng chờ, rồi app chết trước khi ack bản gốc), và bản kia có thể nằm trong queue lỗi hàng
     * tuần trước khi có người chạy lại. Runbook: không chạy lại tin cũ hơn chừng này.
     */
    static final Duration PROCESSED_RETENTION = Duration.ofDays(30);

    private final OutboxRelay relay;
    private final OutboxStore store;
    private final Clock clock;

    /**
     * Lưới an toàn: sự kiện còn lại sau khi app chết, và các lần thử lại. Không cần ShedLock:
     * {@code SKIP LOCKED} đã cho nhiều instance chạy cùng lúc mà không giẫm lên nhau.
     */
    @Scheduled(fixedDelayString = "${strideshop.outbox.relay-interval:PT1S}")
    public void relay() {
        relay.drain();
    }

    /** Sự kiện đã bỏ cuộc ({@code failed_at}) không bị xóa: phải có người xem. */
    @Scheduled(cron = "${strideshop.outbox.cleanup-cron:0 3 21 * * *}", zone = "UTC")
    @SchedulerLock(name = "outbox-cleanup", lockAtMostFor = "PT10M")
    public void cleanUp() {
        Instant now = Instant.now(clock);
        int events = store.deletePublishedBefore(now.minus(RETENTION));
        int marks = store.deleteProcessedBefore(now.minus(PROCESSED_RETENTION));
        log.info("outbox.cleanup events={} processed={}", events, marks);
    }
}
