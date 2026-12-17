package com.strideshop.common.messaging.outbox;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import org.slf4j.MDC;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;
import org.springframework.transaction.support.TransactionTemplate;

import com.strideshop.common.domain.event.DomainEvent;
import com.strideshop.common.messaging.outbox.EventSubscriptions.Subscription;
import com.strideshop.common.web.RequestIdFilter;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import tools.jackson.databind.json.JsonMapper;

/**
 * Đọc outbox và giao cho các bên nhận (EVT-01, ADR-0014). Mỗi sự kiện:
 *
 * <ol>
 *   <li>mở transaction, khóa một dòng tới hạn;
 *   <li>giao cho từng bên nhận, mỗi bên một transaction riêng ({@link EventDelivery});
 *   <li>mọi bên xong thì đánh dấu {@code published_at}, có bên lỗi thì hẹn lần sau; commit.
 * </ol>
 *
 * <p><b>Ít nhất một lần.</b> Đánh dấu ở bước 3 đứng sau việc ở bước 2. App chết ở giữa thì sự kiện
 * được giao lại, không mất. Đảo lại (đánh dấu trước, làm sau) thì chết ở giữa là mất việc. Không có
 * thứ tự nào cho "đúng một lần"; bên nhận tự chặn lần lặp bằng {@code processed_event}.
 *
 * <p><b>Một lượt chạy mỗi instance.</b> Giao một sự kiện cần hai kết nối DB cùng lúc (khóa dòng
 * outbox, và transaction của bên nhận). Mỗi đơn mở một lượt riêng thì khi đông, mọi lượt giữ một
 * kết nối và chờ kết nối thứ hai: cả pool treo, đúng lỗi của REV-03. Một lượt thì tối đa hai.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class OutboxRelay {

    /** Chờ sau lần hỏng thứ 1, 2, 3, 4. Hỏng lần thứ 5 thì thôi (D-6). */
    static final List<Duration> BACKOFF =
            List.of(
                    Duration.ofSeconds(5),
                    Duration.ofSeconds(30),
                    Duration.ofMinutes(5),
                    Duration.ofMinutes(30));

    private final OutboxStore store;
    private final EventSubscriptions subscriptions;
    private final EventDelivery delivery;
    private final JsonMapper json;
    private final TransactionTemplate transaction;
    private final Clock clock;

    /** Số lần được gọi mà chưa phục vụ; 0 là không có lượt nào đang chạy. */
    private final AtomicInteger calls = new AtomicInteger();

    /**
     * Vừa commit xong một sự kiện thì giao ngay, khỏi chờ job mỗi giây. Chỉ để nhanh: app chết
     * trước dòng này thì job vẫn thấy dòng trong bảng.
     */
    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onAppended(OutboxWriter.Appended signal) {
        drain();
    }

    /**
     * Giao mọi sự kiện đã tới hạn. Đang có lượt khác chạy thì chỉ để lại lời nhắn rồi về: lượt đó
     * sẽ quét thêm một vòng trước khi nghỉ, nên sự kiện vừa ghi không bị bỏ sót.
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
     * @return {@code false} khi không còn gì tới hạn
     */
    private boolean relayNext() {
        return Boolean.TRUE.equals(
                transaction.execute(
                        status ->
                                store.lockNextDue(Instant.now(clock))
                                        .map(
                                                event -> {
                                                    relay(event);
                                                    return true;
                                                })
                                        .orElse(false)));
    }

    private void relay(OutboxEvent row) {
        String callerRequestId = MDC.get(RequestIdFilter.MDC_KEY);
        putRequestId(row.requestId());
        try {
            List<String> errors = deliverToAll(row);
            if (errors.isEmpty()) {
                store.markPublished(row.id(), Instant.now(clock));
            } else {
                recordFailure(row, String.join("; ", errors));
            }
        } finally {
            putRequestId(callerRequestId);
        }
    }

    /** Bên nhận đầu lỗi thì các bên sau vẫn được giao (TD-16). */
    private List<String> deliverToAll(OutboxEvent row) {
        DomainEvent event;
        try {
            event = json.readValue(row.payload(), subscriptions.typeOf(row.type()));
        } catch (RuntimeException e) {
            log.warn("outbox.event.unreadable id={} type={}", row.id(), row.type(), e);
            return List.of("unreadable: " + e.getClass().getSimpleName());
        }
        List<String> errors = new ArrayList<>();
        for (Subscription to : subscriptions.of(row.type())) {
            try {
                delivery.deliver(to, event);
            } catch (RuntimeException e) {
                log.warn(
                        "outbox.delivery.failed consumer={} type={} id={} attempt={}",
                        to.consumer(),
                        row.type(),
                        row.id(),
                        row.attempts() + 1,
                        e);
                // Chỉ tên lỗi: message có thể mang dữ liệu cá nhân, mà cột này ở lại trong DB.
                errors.add(to.consumer() + ": " + e.getClass().getSimpleName());
            }
        }
        return errors;
    }

    private void recordFailure(OutboxEvent row, String error) {
        int attempts = row.attempts() + 1;
        Instant now = Instant.now(clock);
        if (attempts > BACKOFF.size()) {
            store.giveUp(row.id(), attempts, now, error);
            log.error("outbox.event.gave-up id={} type={} {}", row.id(), row.type(), error);
        } else {
            store.retryAt(row.id(), attempts, now.plus(BACKOFF.get(attempts - 1)), error);
        }
    }

    private static void putRequestId(String requestId) {
        if (requestId == null) {
            MDC.remove(RequestIdFilter.MDC_KEY);
        } else {
            MDC.put(RequestIdFilter.MDC_KEY, requestId);
        }
    }
}
