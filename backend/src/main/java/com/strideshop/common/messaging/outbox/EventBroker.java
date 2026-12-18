package com.strideshop.common.messaging.outbox;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.UUID;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

import org.springframework.amqp.AmqpException;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageBuilder;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.amqp.rabbit.connection.CorrelationData;
import org.springframework.amqp.rabbit.connection.CorrelationData.Confirm;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Component;

import lombok.RequiredArgsConstructor;

/**
 * Gửi tin lên RabbitMQ và <b>chờ broker xác nhận</b> (publisher confirm). Không chờ thì method trả
 * về khi tin mới nằm trong bộ đệm mạng: vòng giao đánh dấu xong, broker chết, sự kiện mất. Với
 * queue bền và tin bền như ở đây, broker chỉ xác nhận sau khi đã ghi đĩa.
 *
 * <p>Hai loại lỗi, nơi gọi xử lý khác nhau:
 *
 * <ul>
 *   <li>{@link AmqpException}: không nói chuyện được với broker. Không phải lỗi của sự kiện.
 *   <li>{@link UnroutableEventException}: broker nhận nhưng không có queue nào để bỏ vào.
 * </ul>
 */
@Component
@RequiredArgsConstructor
class EventBroker {

    static final class UnroutableEventException extends RuntimeException {
        UnroutableEventException(String target) {
            super("No queue takes " + target);
        }
    }

    static final String REQUEST_ID = "x-request-id";

    /** Số lần bên nhận đã hỏng với tin này. */
    static final String FAILURES = "x-failures";

    static final String ERROR = "x-error";

    private static final Duration CONFIRM_TIMEOUT = Duration.ofSeconds(5);

    private final RabbitTemplate rabbit;

    void publish(OutboxEvent event) {
        Message message =
                MessageBuilder.withBody(event.payload().getBytes(StandardCharsets.UTF_8))
                        .setContentType(MessageProperties.CONTENT_TYPE_JSON)
                        .setMessageId(event.id().toString())
                        .setType(event.type())
                        .build();
        if (event.requestId() != null) {
            message.getMessageProperties().setHeader(REQUEST_ID, event.requestId());
        }
        send(EventTopology.EVENTS, event.type(), message);
    }

    /** Để lại ở phòng chờ {@code delay}, rồi tự về queue của đúng bên nhận này. */
    void retryLater(String consumer, Message failed, int failures, Duration delay) {
        Message copy = copyOf(failed);
        copy.getMessageProperties().setHeader(FAILURES, failures);
        send(EventTopology.retryOf(delay), EventTopology.queueOf(consumer), copy);
    }

    /**
     * Không mang theo {@link #FAILURES}: người chuyển tin về queue cũ thì nó lại được đủ số lần.
     */
    void giveUp(String consumer, Message failed, String error) {
        Message copy = copyOf(failed);
        copy.getMessageProperties().setHeader(ERROR, error);
        send("", EventTopology.failedQueueOf(consumer), copy);
    }

    private static Message copyOf(Message message) {
        MessageProperties from = message.getMessageProperties();
        Message copy =
                MessageBuilder.withBody(message.getBody())
                        .setContentType(from.getContentType())
                        .setMessageId(from.getMessageId())
                        .setType(from.getType())
                        .build();
        Object requestId = from.getHeaders().get(REQUEST_ID);
        if (requestId != null) {
            copy.getMessageProperties().setHeader(REQUEST_ID, requestId);
        }
        return copy;
    }

    private void send(String exchange, String routingKey, Message message) {
        CorrelationData sent = new CorrelationData(UUID.randomUUID().toString());
        rabbit.send(exchange, routingKey, message, sent);
        Confirm confirm = awaitConfirm(sent);
        if (!confirm.ack()) {
            throw new AmqpException("Broker refused the message: " + confirm.reason());
        }
        // Không có queue nào khớp: broker trả tin lại trước rồi vẫn xác nhận
        if (sent.getReturned() != null) {
            throw new UnroutableEventException(exchange + "/" + routingKey);
        }
    }

    private static Confirm awaitConfirm(CorrelationData sent) {
        try {
            return sent.getFuture().get(CONFIRM_TIMEOUT.toMillis(), TimeUnit.MILLISECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new AmqpException("Interrupted while waiting for the broker", e);
        } catch (ExecutionException | TimeoutException e) {
            throw new AmqpException("No confirm from the broker", e);
        }
    }
}
