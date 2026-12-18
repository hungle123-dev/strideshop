package com.strideshop.common.messaging.outbox;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.AmqpException;
import org.springframework.transaction.support.TransactionCallback;
import org.springframework.transaction.support.TransactionTemplate;

import com.strideshop.common.messaging.outbox.EventBroker.UnroutableEventException;

/** EVT-01, EVT-02: one run at a time per instance, and whose fault a failed sending is. */
class OutboxRelayTest {

    private static final Instant NOW = Instant.parse("2026-12-17T10:00:00Z");

    private final OutboxStore store = mock(OutboxStore.class);
    private final EventBroker broker = mock(EventBroker.class);
    private final TransactionTemplate transaction = mock(TransactionTemplate.class);
    private final OutboxRelay relay =
            new OutboxRelay(
                    store,
                    broker,
                    new OutboxProperties(),
                    transaction,
                    Clock.fixed(NOW, ZoneOffset.UTC));

    private final OutboxEvent first = row(0);
    private final OutboxEvent second = row(0);

    @BeforeEach
    void setUp() {
        when(transaction.execute(any()))
                .thenAnswer(
                        call -> call.<TransactionCallback<?>>getArgument(0).doInTransaction(null));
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
                .when(broker)
                .publish(any());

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

    /** However long the broker is down, the event must not run out of attempts. */
    @Test
    void brokerDown_isNotHeldAgainstTheEvent() {
        when(store.lockNextDue(NOW)).thenReturn(Optional.of(first));
        doThrow(new AmqpException("down")).when(broker).publish(any());

        for (int i = 0; i < 100; i++) {
            relay.drain(); // also: each run stops at the first refusal instead of looping
        }

        verify(store, never()).retryAt(any(), anyInt(), any(), anyString());
        verify(store, never()).giveUp(any(), anyInt(), any(), anyString());
        verify(store, never()).markPublished(any(), any());

        doNothing().when(broker).publish(any());
        when(store.lockNextDue(NOW)).thenReturn(Optional.of(first), Optional.empty());
        relay.drain();
        verify(store).markPublished(first.id(), NOW);
    }

    @Test
    void noQueueTakesTheEvent_itStepsAside_andTheNextOneGoesOut() {
        when(store.lockNextDue(NOW))
                .thenReturn(Optional.of(first), Optional.of(second), Optional.empty());
        doThrow(new UnroutableEventException("x")).when(broker).publish(first);

        relay.drain();

        verify(store)
                .retryAt(
                        first.id(), 1, NOW.plus(Duration.ofSeconds(5)), "UnroutableEventException");
        verify(store).markPublished(second.id(), NOW);
    }

    @Test
    void stillNoQueueAfterTheLastWait_isGivenUp() {
        OutboxEvent last = row(4);
        when(store.lockNextDue(NOW)).thenReturn(Optional.of(last), Optional.empty());
        doThrow(new UnroutableEventException("x")).when(broker).publish(last);

        relay.drain();

        verify(store).giveUp(last.id(), 5, NOW, "UnroutableEventException");
        verify(store, never()).retryAt(any(), anyInt(), any(), anyString());
    }

    private static OutboxEvent row(int attempts) {
        return new OutboxEvent(UUID.randomUUID(), "SomeEvent", "{}", null, attempts);
    }
}
