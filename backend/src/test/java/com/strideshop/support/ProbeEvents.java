package com.strideshop.support;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.atomic.AtomicInteger;

import org.slf4j.MDC;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;

import com.strideshop.common.domain.event.DomainEvent;
import com.strideshop.common.messaging.outbox.EventConsumer;
import com.strideshop.common.messaging.outbox.EventSubscriptions;

/**
 * Two outbox consumers that only take notes, so the outbox can be tested without orders (EVT-01).
 * In the shared context of {@link IntegrationTest}; nothing but the outbox tests publishes {@link
 * ProbeEvent}.
 */
@TestConfiguration(proxyBeanMethods = false)
public class ProbeEvents {

    public record ProbeEvent(
            UUID eventId, Instant occurredAt, String note, Map<UUID, Integer> quantities)
            implements DomainEvent {

        public static ProbeEvent of(String note) {
            return new ProbeEvent(
                    UUID.randomUUID(),
                    Instant.parse("2026-12-17T10:00:00Z"),
                    note,
                    Map.of(UUID.randomUUID(), 2));
        }
    }

    /** Nobody subscribes to this one. */
    public record UnheardEvent(UUID eventId, Instant occurredAt) implements DomainEvent {}

    @Bean
    Probe probeA() {
        return new Probe("probe-a");
    }

    @Bean
    Probe probeB() {
        return new Probe("probe-b");
    }

    public static class Probe implements EventConsumer {

        private final String name;
        private final ConcurrentLinkedQueue<ProbeEvent> received = new ConcurrentLinkedQueue<>();
        private final Map<UUID, String> requestIds = new ConcurrentHashMap<>();
        private final AtomicInteger attempts = new AtomicInteger();
        private volatile boolean broken;

        Probe(String name) {
            this.name = name;
        }

        @Override
        public String name() {
            return name;
        }

        @Override
        public void subscribe(EventSubscriptions on) {
            on.event(ProbeEvent.class, this::onProbe);
        }

        private void onProbe(ProbeEvent event) {
            attempts.incrementAndGet();
            if (broken) {
                throw new IllegalStateException(name + " is broken");
            }
            received.add(event);
            requestIds.put(event.eventId(), String.valueOf(MDC.get("requestId")));
        }

        public List<ProbeEvent> received() {
            return List.copyOf(received);
        }

        public String requestIdOf(ProbeEvent event) {
            return requestIds.get(event.eventId());
        }

        public int attempts() {
            return attempts.get();
        }

        public void breakDown() {
            broken = true;
        }

        public void repair() {
            broken = false;
        }

        public void reset() {
            broken = false;
            received.clear();
            requestIds.clear();
            attempts.set(0);
        }
    }
}
