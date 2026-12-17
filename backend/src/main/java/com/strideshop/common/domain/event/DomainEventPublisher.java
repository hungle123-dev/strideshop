package com.strideshop.common.domain.event;

import java.util.Collection;

/**
 * Phát domain event cho phần còn lại của ứng dụng (docs/15 §4.8). Service gọi sau khi lưu
 * aggregate, <b>trong transaction đang chạy</b>: sự kiện được ghi vào outbox cùng transaction đó,
 * nên commit thì chắc chắn tới bên nhận, rollback thì không có gì (EVT-01, ADR-0014).
 */
public interface DomainEventPublisher {

    void publish(DomainEvent event);

    default void publishAll(Collection<? extends DomainEvent> events) {
        events.forEach(this::publish);
    }
}
