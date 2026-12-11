package com.strideshop.common.domain.event;

import java.time.Instant;
import java.util.UUID;

/** Việc đã xảy ra trong domain mà module khác cần biết. */
public interface DomainEvent {

    UUID eventId();

    Instant occurredAt();

    default String eventType() {
        return getClass().getSimpleName();
    }
}
