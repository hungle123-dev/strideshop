package com.strideshop.common.messaging.outbox;

import java.time.Clock;
import java.time.Instant;

import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import com.strideshop.common.domain.event.DomainEvent;
import com.strideshop.common.messaging.outbox.EventSubscriptions.Subscription;

import lombok.RequiredArgsConstructor;

/**
 * Giao một sự kiện cho một bên nhận, trong transaction riêng ({@code REQUIRES_NEW}): bên này lỗi
 * thì chỉ việc của bên này rollback.
 */
@Component
@RequiredArgsConstructor
class EventDelivery {

    private final OutboxStore store;
    private final Clock clock;

    /**
     * Dấu "đã xử lý" và việc của bên nhận cùng commit hoặc cùng rollback. Nhờ vậy sự kiện tới hai
     * lần chỉ gây một lần thay đổi trong DB (D-4): vòng giao gửi trùng, hoặc RabbitMQ giao lại, đều
     * dừng ở đây.
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void deliver(Subscription to, DomainEvent event) {
        if (store.markProcessed(to.consumer(), event.eventId(), Instant.now(clock))) {
            to.handler().accept(event);
        }
    }
}
