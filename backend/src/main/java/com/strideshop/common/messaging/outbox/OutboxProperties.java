package com.strideshop.common.messaging.outbox;

import java.time.Duration;
import java.util.List;

import org.springframework.boot.context.properties.ConfigurationProperties;

import lombok.Getter;
import lombok.Setter;

/** {@code strideshop.outbox.*} (EVT-02). */
@Getter
@Setter
@ConfigurationProperties("strideshop.outbox")
class OutboxProperties {

    /**
     * Chờ bao lâu sau lần hỏng thứ 1, 2, 3… Hỏng thêm một lần sau khoảng cuối cùng thì thôi (D-6).
     * Mỗi khoảng là một queue chờ trên RabbitMQ ({@link EventTopology}).
     */
    private List<Duration> retryDelays =
            List.of(
                    Duration.ofSeconds(5),
                    Duration.ofSeconds(30),
                    Duration.ofMinutes(5),
                    Duration.ofMinutes(30));
}
