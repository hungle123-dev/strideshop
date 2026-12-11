package com.strideshop.common.domain.model;

import java.util.ArrayList;
import java.util.List;

import com.strideshop.common.domain.event.DomainEvent;

/** Gốc aggregate: gom domain event phát sinh trong một thao tác để service publish sau khi lưu. */
public abstract class AggregateRoot<ID> extends Entity<ID> {

    private final List<DomainEvent> domainEvents = new ArrayList<>();

    protected void registerEvent(DomainEvent event) {
        if (event == null) {
            throw new IllegalArgumentException("event must not be null");
        }
        domainEvents.add(event);
    }

    /** Trả các event chưa publish rồi xoá chúng khỏi aggregate. */
    public List<DomainEvent> pullDomainEvents() {
        List<DomainEvent> events = List.copyOf(domainEvents);
        domainEvents.clear();
        return events;
    }
}
