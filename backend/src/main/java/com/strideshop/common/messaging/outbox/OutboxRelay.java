package com.strideshop.common.messaging.outbox;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import org.springframework.amqp.AmqpException;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;
import org.springframework.transaction.support.TransactionTemplate;

import com.strideshop.common.messaging.outbox.EventBroker.UnroutableEventException;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Đọc outbox và gửi lên RabbitMQ (EVT-01, EVT-02; ADR-0014, ADR-0015). Mỗi sự kiện một transaction:
 *
 * <ol>
 *   <li>khóa một dòng tới hạn;
 *   <li>gửi lên broker, chờ broker xác nhận đã giữ ({@link EventBroker});
 *   <li>đánh dấu {@code published_at}; commit.
 * </ol>
 *
 * <p><b>Ít nhất một lần.</b> Đánh dấu ở bước 3 đứng sau việc ở bước 2. App chết ở giữa thì sự kiện
 * được gửi lại, không mất. Đảo lại (đánh dấu trước, gửi sau) thì chết ở giữa là mất sự kiện. Không
 * có thứ tự nào cho "đúng một lần"; bên nhận tự chặn lần lặp bằng {@code processed_event}.
 *
 * <p><b>Một lượt chạy mỗi instance</b>: mỗi lượt giữ một kết nối DB trong lúc chờ broker. Broker
 * chậm mà mỗi đơn mở một lượt riêng thì chúng chiếm hết pool, khách không đặt được đơn.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class OutboxRelay {

    private final OutboxStore store;
    private final EventBroker broker;
    private final OutboxProperties properties;
    private final TransactionTemplate transaction;
    private final Clock clock;

    /** Số lần được gọi mà chưa phục vụ; 0 là không có lượt nào đang chạy. */
    private final AtomicInteger calls = new AtomicInteger();

    /** Chỉ để ghi log lúc đổi trạng thái, không ghi lại mỗi giây. */
    private volatile boolean brokerDown;

    /**
     * Vừa commit xong một sự kiện thì gửi ngay, khỏi chờ job mỗi giây. Chỉ để nhanh: app chết trước
     * dòng này thì job vẫn thấy dòng trong bảng.
     */
    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onAppended(OutboxWriter.Appended signal) {
        drain();
    }

    /**
     * Gửi mọi sự kiện đã tới hạn. Đang có lượt khác chạy thì chỉ để lại lời nhắn rồi về: lượt đó sẽ
     * quét thêm một vòng trước khi nghỉ, nên sự kiện vừa ghi không bị bỏ sót.
     */
    public void drain() {
        if (calls.getAndIncrement() > 0) {
            return;
        }
        try {
            int served;
            do {
                served = calls.get();
                while (relayNext()) {
                    // còn sự kiện tới hạn
                }
            } while (calls.addAndGet(-served) > 0);
        } catch (RuntimeException e) {
            calls.set(0); // DB lỗi: mở khóa cho lượt sau thử lại
            throw e;
        }
    }

    /**
     * @return {@code false} khi không còn gì tới hạn, hoặc broker không trả lời
     */
    private boolean relayNext() {
        return Boolean.TRUE.equals(
                transaction.execute(
                        status ->
                                store.lockNextDue(Instant.now(clock))
                                        .map(this::relay)
                                        .orElse(false)));
    }

    private boolean relay(OutboxEvent row) {
        try {
            broker.publish(row);
        } catch (AmqpException e) {
            // Lỗi của broker, không phải của sự kiện: không tính là một lần hỏng. Broker tắt cả
            // ngày
            // thì sự kiện chờ cả ngày. Gửi tiếp dòng sau cũng vô ích nên dừng, job giây sau thử
            // lại.
            if (!brokerDown) {
                brokerDown = true;
                log.warn("outbox.broker.down events wait in the outbox", e);
            }
            return false;
        } catch (UnroutableEventException e) {
            recordFailure(row, e);
            return true;
        }
        if (brokerDown) {
            brokerDown = false;
            log.info("outbox.broker.up");
        }
        store.markPublished(row.id(), Instant.now(clock));
        return true;
    }

    /**
     * Không queue nào nhận: ai đó xóa queue, hoặc bản mới chưa kịp khai báo. Đừng chặn dòng sau.
     */
    private void recordFailure(OutboxEvent row, RuntimeException error) {
        List<Duration> delays = properties.getRetryDelays();
        int attempts = row.attempts() + 1;
        Instant now = Instant.now(clock);
        String name = error.getClass().getSimpleName();
        if (attempts > delays.size()) {
            store.giveUp(row.id(), attempts, now, name);
            log.error("outbox.event.gave-up id={} type={}", row.id(), row.type(), error);
        } else {
            store.retryAt(row.id(), attempts, now.plus(delays.get(attempts - 1)), name);
            log.warn("outbox.event.unroutable id={} type={}", row.id(), row.type(), error);
        }
    }
}
