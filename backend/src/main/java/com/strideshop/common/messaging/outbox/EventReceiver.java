package com.strideshop.common.messaging.outbox;

import java.time.Duration;
import java.util.List;

import org.slf4j.MDC;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.amqp.rabbit.annotation.RabbitListenerConfigurer;
import org.springframework.amqp.rabbit.config.SimpleRabbitListenerEndpoint;
import org.springframework.amqp.rabbit.listener.RabbitListenerEndpointRegistrar;
import org.springframework.stereotype.Component;

import com.strideshop.common.domain.event.DomainEvent;
import com.strideshop.common.web.RequestIdFilter;

import io.micrometer.core.instrument.MeterRegistry;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import tools.jackson.databind.json.JsonMapper;

/**
 * Lấy tin từ queue của từng {@link EventConsumer} và giao cho nó (EVT-02).
 *
 * <p>Method {@link #receive} trả về bình thường thì Spring báo broker "xong" (ack) và tin biến mất.
 * App chết trước đó thì broker tự giao lại, nên ở đây cũng là <b>ít nhất một lần</b>; {@link
 * EventDelivery} chặn lần lặp.
 *
 * <p>Bên nhận lỗi: gửi bản sao sang phòng chờ, rồi mới ack bản gốc. Chết ở giữa thì có hai bản, vẫn
 * do {@link EventDelivery} chặn. Đảo lại thì mất tin.
 */
@Slf4j
@Component
@RequiredArgsConstructor
class EventReceiver implements RabbitListenerConfigurer {

    private final List<EventConsumer> consumers;
    private final EventSubscriptions subscriptions;
    private final EventDelivery delivery;
    private final EventBroker broker;
    private final OutboxProperties properties;
    private final JsonMapper json;
    private final MeterRegistry meters;

    /** Mỗi bên nhận một queue, một luồng: bên này chậm hay lỗi không làm bên kia chờ. */
    @Override
    public void configureRabbitListeners(RabbitListenerEndpointRegistrar registrar) {
        for (EventConsumer consumer : consumers) {
            String name = consumer.name();
            SimpleRabbitListenerEndpoint endpoint = new SimpleRabbitListenerEndpoint();
            endpoint.setId(name);
            endpoint.setQueueNames(EventTopology.queueOf(name));
            endpoint.setMessageListener(message -> receive(name, message));
            registrar.registerEndpoint(endpoint);
        }
    }

    void receive(String consumer, Message message) {
        MessageProperties about = message.getMessageProperties();
        if (about.getHeaders().get(EventBroker.REQUEST_ID) instanceof String requestId) {
            MDC.put(RequestIdFilter.MDC_KEY, requestId);
        }
        try {
            DomainEvent event =
                    json.readValue(message.getBody(), subscriptions.typeOf(about.getType()));
            delivery.deliver(subscriptions.of(consumer, about.getType()), event);
        } catch (RuntimeException e) {
            recordFailure(consumer, message, e);
        } finally {
            MDC.remove(RequestIdFilter.MDC_KEY);
        }
    }

    /** Broker cũng hỏng thì lỗi bay ra ngoài: tin chưa ack nên vẫn nằm ở queue, được giao lại. */
    private void recordFailure(String consumer, Message message, RuntimeException error) {
        MessageProperties about = message.getMessageProperties();
        Object before = about.getHeaders().get(EventBroker.FAILURES);
        int failures = before instanceof Number n ? n.intValue() + 1 : 1;
        List<Duration> delays = properties.getRetryDelays();
        if (failures <= delays.size()) {
            broker.retryLater(consumer, message, failures, delays.get(failures - 1));
            log.warn(
                    "event.delivery.failed consumer={} type={} id={} failures={}",
                    consumer,
                    about.getType(),
                    about.getMessageId(),
                    failures,
                    error);
            return;
        }
        // Chỉ tên lỗi: message của lỗi có thể mang dữ liệu cá nhân, mà tin này nằm lại lâu
        broker.giveUp(consumer, message, error.getClass().getSimpleName());
        meters.counter("events.failed", "consumer", consumer).increment();
        log.error(
                "event.delivery.gave-up consumer={} type={} id={}",
                consumer,
                about.getType(),
                about.getMessageId(),
                error);
    }
}
