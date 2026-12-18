package com.strideshop.common.messaging.outbox;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;

import org.springframework.stereotype.Component;

import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.binder.MeterBinder;
import lombok.RequiredArgsConstructor;

/**
 * {@code outbox_lag_seconds} (docs/11 §2): sự kiện chờ lâu nhất đã chờ bao lâu. Bình thường gần 0;
 * tăng mãi là RabbitMQ tắt hoặc vòng giao không chạy. Chỉ hỏi DB khi có người đọc số đo.
 */
@Component
@RequiredArgsConstructor
class OutboxMetrics implements MeterBinder {

    private final OutboxStore store;
    private final Clock clock;

    @Override
    public void bindTo(MeterRegistry registry) {
        Gauge.builder("outbox.lag", this, OutboxMetrics::lagSeconds)
                .description("Age of the oldest event still waiting in the outbox")
                .baseUnit("seconds")
                .register(registry);
    }

    double lagSeconds() {
        return store.oldestWaiting()
                .map(since -> Duration.between(since, Instant.now(clock)).toMillis() / 1000.0)
                .orElse(0.0);
    }
}
