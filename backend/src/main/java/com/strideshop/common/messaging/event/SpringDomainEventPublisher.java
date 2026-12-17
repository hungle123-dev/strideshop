package com.strideshop.common.messaging.event;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;

import com.strideshop.common.domain.event.DomainEvent;
import com.strideshop.common.domain.event.DomainEventPublisher;
import com.strideshop.common.messaging.outbox.OutboxWriter;

import lombok.RequiredArgsConstructor;

/**
 * Một sự kiện đi hai đường (ADR-0014):
 *
 * <ul>
 *   <li>Spring, ngay tại đây: cho listener phải chạy <b>cùng transaction</b>, như {@code
 *       PaymentSucceededEvent} → đơn {@code PAID} (ADR-0012).
 *   <li>Outbox: cho phản ứng phụ, chạy sau commit và không mất khi app chết.
 * </ul>
 */
@Component
@RequiredArgsConstructor
public class SpringDomainEventPublisher implements DomainEventPublisher {

    private final ApplicationEventPublisher delegate;
    private final OutboxWriter outbox;

    @Override
    public void publish(DomainEvent event) {
        delegate.publishEvent(event);
        outbox.append(event);
    }
}
