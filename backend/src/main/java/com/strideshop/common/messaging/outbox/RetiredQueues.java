package com.strideshop.common.messaging.outbox;

import java.util.List;

import org.springframework.amqp.core.AmqpAdmin;
import org.springframework.amqp.rabbit.connection.ConnectionFactory;
import org.springframework.beans.factory.InitializingBean;
import org.springframework.stereotype.Component;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Xóa queue của các bên nhận đã bỏ (REV-07, A-1). {@link EventTopology} chỉ khai báo, mà queue và
 * binding trên RabbitMQ là bền: bỏ một bên nhận khỏi code thì binding cũ vẫn bỏ tin vào queue không
 * ai đọc, chồng mãi.
 *
 * <p>Chạy mỗi lần nối được tới broker, như việc khai báo. Queue chính xóa luôn: tin trong đó không
 * còn ai làm. Queue lỗi chỉ xóa khi rỗng: tin trong đó đang chờ người xem.
 */
@Slf4j
@Component
@RequiredArgsConstructor
class RetiredQueues implements InitializingBean {

    /** Bên nhận đã bỏ. Không được dùng lại tên trong đây cho bên nhận mới. */
    static final List<String> CONSUMERS =
            List.of(
                    "cart-cleanup", // REV-07: hàng rời giỏ ngay lúc đặt
                    "order-confirmation"); // NOTI-01: thay bằng order-email

    private final ConnectionFactory connections;
    private final AmqpAdmin admin;

    @Override
    public void afterPropertiesSet() {
        connections.addConnectionListener(connection -> removeAll());
    }

    void removeAll() {
        for (String consumer : CONSUMERS) {
            if (admin.deleteQueue(EventTopology.queueOf(consumer))) {
                log.info("events.queue.retired consumer={}", consumer);
            }
            String failed = EventTopology.failedQueueOf(consumer);
            if (admin.getQueueInfo(failed) == null) {
                continue;
            }
            if (admin.getQueueInfo(failed).getMessageCount() == 0) {
                admin.deleteQueue(failed);
            } else {
                log.warn(
                        "events.queue.retired.failed-not-empty queue={}: look, then delete",
                        failed);
            }
        }
    }
}
