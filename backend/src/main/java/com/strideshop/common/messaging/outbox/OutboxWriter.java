package com.strideshop.common.messaging.outbox;

import java.time.Clock;
import java.time.Instant;

import org.slf4j.MDC;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import com.strideshop.common.domain.event.DomainEvent;
import com.strideshop.common.web.RequestIdFilter;

import lombok.RequiredArgsConstructor;
import tools.jackson.databind.json.JsonMapper;

/** Ghi sự kiện vào outbox, chỉ khi có bên nhận (ADR-0014, D-1). */
@Component
@RequiredArgsConstructor
public class OutboxWriter {

    /** Báo cho {@link OutboxRelay} là có việc mới; chỉ tới nơi khi transaction đã commit. */
    record Appended() {}

    private final EventSubscriptions subscriptions;
    private final OutboxStore store;
    private final JsonMapper json;
    private final ApplicationEventPublisher spring;
    private final Clock clock;

    /**
     * {@code MANDATORY}: gọi ngoài transaction là lỗi. Lúc đó dòng outbox tự commit một mình, mất
     * đúng điều outbox hứa: dữ liệu và sự kiện cùng có hoặc cùng không.
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public void append(DomainEvent event) {
        if (!subscriptions.wants(event)) {
            return;
        }
        store.append(
                event.eventId(),
                event.eventType(),
                json.writeValueAsString(event),
                MDC.get(RequestIdFilter.MDC_KEY),
                Instant.now(clock));
        spring.publishEvent(new Appended());
    }
}
