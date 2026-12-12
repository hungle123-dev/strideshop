package com.strideshop.common.domain.event;

import java.util.Collection;

/**
 * Phát domain event cho phần còn lại của ứng dụng (docs/15 §4.8). Service gọi sau khi lưu
 * aggregate, trong transaction đang chạy: listener {@code AFTER_COMMIT} chỉ chạy khi transaction
 * commit, rollback thì event mất theo. M3 phát trong cùng app; M6 đổi sang outbox (TD-02).
 */
public interface DomainEventPublisher {

    void publish(DomainEvent event);

    default void publishAll(Collection<? extends DomainEvent> events) {
        events.forEach(this::publish);
    }
}
