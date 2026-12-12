package com.strideshop.common.messaging.event;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;

import com.strideshop.common.domain.event.DomainEvent;
import com.strideshop.common.domain.event.DomainEventPublisher;

import lombok.RequiredArgsConstructor;

/** {@link DomainEventPublisher} qua {@link ApplicationEventPublisher} của Spring, như A1A. */
@Component
@RequiredArgsConstructor
public class SpringDomainEventPublisher implements DomainEventPublisher {

    private final ApplicationEventPublisher delegate;

    @Override
    public void publish(DomainEvent event) {
        delegate.publishEvent(event);
    }
}
