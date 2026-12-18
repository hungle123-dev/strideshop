package com.strideshop.common.messaging.outbox;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Declarable;
import org.springframework.amqp.core.Declarables;
import org.springframework.amqp.core.FanoutExchange;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.amqp.rabbit.config.ContainerCustomizer;
import org.springframework.amqp.rabbit.listener.SimpleMessageListenerContainer;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Lazy;
import org.springframework.util.backoff.ExponentialBackOff;

/**
 * Exchange và queue trên RabbitMQ (EVT-02, ADR-0015). Spring khai báo chúng mỗi lần nối được tới
 * broker, nên broker mới tinh cũng tự có đủ.
 *
 * <pre>
 * strideshop.events ──OrderPlacedEvent──► events.cart-cleanup ──► bên nhận
 *                                               ▲        │ lỗi
 *                              hết giờ, tự về   │        ▼
 *                                         events.retry.PT5S, PT30S, PT5M, PT30M
 *                                                        │ hỏng quá số lần
 *                                                        ▼
 *                                         events.cart-cleanup.failed   (chờ người xem)
 * </pre>
 *
 * <p>Tên trong hình là ví dụ (bên nhận này đã bỏ ở REV-07, xem {@link RetiredQueues}).
 */
@Configuration
@EnableConfigurationProperties(OutboxProperties.class)
class EventTopology {

    /** Vòng giao gửi vào đây, routing key là tên loại sự kiện. */
    static final String EVENTS = "strideshop.events";

    static String queueOf(String consumer) {
        return "events." + consumer;
    }

    static String failedQueueOf(String consumer) {
        return queueOf(consumer) + ".failed";
    }

    /** Khoảng chờ nằm trong tên: RabbitMQ không cho đổi TTL của queue đã có. */
    static String retryOf(Duration delay) {
        return "events.retry." + delay;
    }

    /**
     * {@code @Lazy}: chỉ dựng khi nối broker lần đầu. Lúc đó {@link EventSubscriptions} đã biết đủ
     * ai nhận gì.
     */
    @Bean
    @Lazy
    Declarables eventQueues(EventSubscriptions subscriptions, OutboxProperties properties) {
        List<Declarable> all = new ArrayList<>();
        TopicExchange events = new TopicExchange(EVENTS);
        all.add(events);
        subscriptions
                .eventTypesByConsumer()
                .forEach(
                        (consumer, types) -> {
                            // Listener ném lỗi (A-4): broker chuyển tin sang queue lỗi, không giao
                            // lại ngay thành vòng lặp nóng.
                            Queue queue =
                                    QueueBuilder.durable(queueOf(consumer))
                                            .deadLetterExchange("")
                                            .deadLetterRoutingKey(failedQueueOf(consumer))
                                            .build();
                            all.add(queue);
                            all.add(QueueBuilder.durable(failedQueueOf(consumer)).build());
                            types.forEach(
                                    type ->
                                            all.add(
                                                    BindingBuilder.bind(queue)
                                                            .to(events)
                                                            .with(type)));
                        });
        properties.getRetryDelays().forEach(delay -> addRetry(all, delay));
        return new Declarables(all);
    }

    /**
     * Broker tắt thì các bên nhận tự nối lại: sau 1 giây, rồi giãn dần tới 15 giây. Mặc định của
     * Spring là 5 giây một lần mãi mãi, mỗi lần một đoạn log dài cho mỗi bên nhận.
     */
    @Bean
    ContainerCustomizer<SimpleMessageListenerContainer> patientReconnect() {
        return container -> {
            ExponentialBackOff backOff = new ExponentialBackOff(1000, 2);
            backOff.setMaxInterval(15_000);
            container.setRecoveryBackOff(backOff);
        };
    }

    /**
     * Phòng chờ dùng chung cho mọi bên nhận. Tin gửi vào mang routing key là tên queue của bên
     * nhận. Hết giờ, RabbitMQ chuyển nó sang exchange mặc định với nguyên routing key đó, tức là về
     * đúng queue cũ; các bên nhận khác không nhận lại.
     */
    private static void addRetry(List<Declarable> all, Duration delay) {
        FanoutExchange exchange = new FanoutExchange(retryOf(delay));
        Queue queue =
                QueueBuilder.durable(retryOf(delay))
                        .ttl(Math.toIntExact(delay.toMillis()))
                        .deadLetterExchange("")
                        .build();
        all.add(exchange);
        all.add(queue);
        all.add(BindingBuilder.bind(queue).to(exchange));
    }
}
