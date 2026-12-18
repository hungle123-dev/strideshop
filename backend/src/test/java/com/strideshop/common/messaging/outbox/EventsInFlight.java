package com.strideshop.common.messaging.outbox;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.jdbc.core.simple.JdbcClient;

import lombok.RequiredArgsConstructor;

/**
 * For {@code AsyncTasks.awaitIdle()} (EVT-02): events that RabbitMQ has but some consumer has not
 * finished. Read from the database, because the broker's own counters lag behind.
 */
@TestConfiguration(proxyBeanMethods = false)
@RequiredArgsConstructor
public class EventsInFlight {

    private final EventSubscriptions subscriptions;
    private final JdbcClient jdbc;

    public boolean none() {
        return subscriptions.eventTypesByConsumer().entrySet().stream()
                .allMatch(
                        entry ->
                                jdbc.sql(
                                                        """
                                                        SELECT count(*) FROM common.outbox_event e
                                                        WHERE e.published_at IS NOT NULL
                                                          AND e.event_type IN (:types)
                                                          AND NOT EXISTS (
                                                            SELECT 1 FROM common.processed_event p
                                                            WHERE p.event_id = e.id AND p.consumer = :consumer)
                                                        """)
                                                .param("types", entry.getValue())
                                                .param("consumer", entry.getKey())
                                                .query(Long.class)
                                                .single()
                                        == 0);
    }
}
