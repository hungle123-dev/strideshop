package com.strideshop.common.messaging.outbox;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.transaction.support.TransactionCallback;
import org.springframework.transaction.support.TransactionTemplate;

import com.strideshop.common.messaging.outbox.EventSubscriptions.Subscription;
import com.strideshop.support.ProbeEvents.UnheardEvent;

import tools.jackson.databind.json.JsonMapper;

/** EVT-01: one run at a time per instance, and no signal lost because of it. */
class OutboxRelayTest {

    private static final Instant NOW = Instant.parse("2026-12-17T10:00:00Z");

    private final OutboxStore store = mock(OutboxStore.class);
    private final EventDelivery delivery = mock(EventDelivery.class);
    private final EventSubscriptions subscriptions = mock(EventSubscriptions.class);
    private final TransactionTemplate transaction = mock(TransactionTemplate.class);
    private final OutboxRelay relay =
            new OutboxRelay(
                    store,
                    subscriptions,
                    delivery,
                    JsonMapper.builder().build(),
                    transaction,
                    Clock.fixed(NOW, ZoneOffset.UTC));

    private final OutboxEvent first = row();
    private final OutboxEvent second = row();

    @BeforeEach
    void setUp() {
        when(transaction.execute(any()))
                .thenAnswer(
                        call -> call.<TransactionCallback<?>>getArgument(0).doInTransaction(null));
        doReturn(UnheardEvent.class).when(subscriptions).typeOf("UnheardEvent");
        when(subscriptions.of("UnheardEvent"))
                .thenReturn(List.of(new Subscription("someone", event -> {})));
    }

    @Test
    void calledWhileRunning_returnsAtOnce_andTheRunningOneLooksAgain() {
        // the second event is committed after the running pass saw an empty table
        when(store.lockNextDue(NOW))
                .thenReturn(Optional.of(first), Optional.empty())
                .thenReturn(Optional.of(second), Optional.empty());
        doAnswer(
                        call -> {
                            relay.drain(); // must not start a second run inside this one
                            return null;
                        })
                .doNothing()
                .when(delivery)
                .deliver(any(), any());

        relay.drain();

        verify(store).markPublished(first.id(), NOW);
        verify(store).markPublished(second.id(), NOW);
    }

    @Test
    void databaseDown_thenBack_theNextCallWorks() {
        when(store.lockNextDue(NOW))
                .thenThrow(new IllegalStateException("database down"))
                .thenReturn(Optional.of(first), Optional.empty());

        assertThatThrownBy(relay::drain).hasMessage("database down");
        relay.drain();

        verify(store).markPublished(first.id(), NOW);
    }

    private static OutboxEvent row() {
        UUID id = UUID.randomUUID();
        return new OutboxEvent(
                id,
                "UnheardEvent",
                "{\"eventId\":\"" + id + "\",\"occurredAt\":\"" + NOW + "\"}",
                null,
                0);
    }
}
