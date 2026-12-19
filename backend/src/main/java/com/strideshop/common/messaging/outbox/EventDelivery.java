package com.strideshop.common.messaging.outbox;

import java.time.Clock;
import java.time.Instant;

import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

import com.strideshop.common.domain.event.DomainEvent;
import com.strideshop.common.messaging.outbox.EventSubscriptions.Subscription;

/**
 * Giao một sự kiện cho một bên nhận. Hai cách, theo việc bên nhận làm ({@link
 * EventConsumer#worksOutsideDatabase}):
 *
 * <ul>
 *   <li><b>Ghi DB</b> (mặc định): trong transaction riêng ({@code REQUIRES_NEW}), cùng với dấu "đã
 *       xử lý". Bên này lỗi thì chỉ việc của bên này rollback; sự kiện tới hai lần chỉ gây một lần
 *       thay đổi (D-4).
 *   <li><b>Việc bên ngoài</b> (gửi email): không mở transaction, xong việc mới ghi dấu (REV-07,
 *       A-2). Không giữ kết nối DB trong lúc chờ máy chủ mail: SMTP chậm không làm hết pool của
 *       khách đang đặt đơn. Chết giữa lúc làm xong và lúc ghi dấu thì làm lại một lần: vẫn ít nhất
 *       một lần, như D-4 đã chấp nhận cho email.
 * </ul>
 */
@Component
class EventDelivery {

    private final OutboxStore store;
    private final Clock clock;
    private final TransactionTemplate newTransaction;

    EventDelivery(OutboxStore store, Clock clock, PlatformTransactionManager transactions) {
        this.store = store;
        this.clock = clock;
        this.newTransaction = new TransactionTemplate(transactions);
        this.newTransaction.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
    }

    public void deliver(Subscription to, DomainEvent event) {
        if (to.outsideDatabase()) {
            deliverOutside(to, event);
            return;
        }
        newTransaction.executeWithoutResult(
                status -> {
                    if (store.markProcessed(to.consumer(), event.eventId(), Instant.now(clock))) {
                        to.handler().accept(event);
                    }
                });
    }

    /** Lỗi thì không ghi dấu: sự kiện quay lại như mọi lần lỗi khác. */
    private void deliverOutside(Subscription to, DomainEvent event) {
        if (store.isProcessed(to.consumer(), event.eventId())) {
            return;
        }
        to.handler().accept(event);
        store.markProcessed(to.consumer(), event.eventId(), Instant.now(clock));
    }
}
