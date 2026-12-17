package com.strideshop.common.domain.model;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import com.strideshop.common.domain.event.DomainEvent;
import com.strideshop.common.domain.util.Preconditions;

/** Gốc aggregate: gom domain event phát sinh trong một thao tác để service publish sau khi lưu. */
public abstract class AggregateRoot<T> extends Entity<T> {

    private List<DomainEvent> domainEvents = new ArrayList<>();

    protected void registerEvent(DomainEvent event) {
        domainEvents.add(Preconditions.requireNonNull(event, "event"));
    }

    /** Giao các event chưa publish cho nơi gọi; aggregate bắt đầu lại với danh sách trống. */
    public List<DomainEvent> pullDomainEvents() {
        List<DomainEvent> pulled = domainEvents;
        domainEvents = new ArrayList<>();
        return Collections.unmodifiableList(pulled);
    }
}
