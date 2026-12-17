package com.strideshop.common.messaging.outbox;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.stream.IntStream;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.transaction.IllegalTransactionStateException;
import org.springframework.transaction.support.TransactionTemplate;

import com.strideshop.common.domain.event.DomainEventPublisher;
import com.strideshop.support.AsyncTasks;
import com.strideshop.support.IntegrationTest;
import com.strideshop.support.ProbeEvents.Probe;
import com.strideshop.support.ProbeEvents.ProbeEvent;
import com.strideshop.support.ProbeEvents.UnheardEvent;

import tools.jackson.databind.json.JsonMapper;

/**
 * EVT-01 on PostgreSQL: an event is never lost and its work is done once, wherever the app dies (M6
 * plan D-2..D-5, ADR-0014). {@link #leaveBehind} writes the row without the signal that follows a
 * commit: exactly what a process killed right after the commit leaves in the table.
 */
@IntegrationTest
class OutboxIT {

    @Autowired DomainEventPublisher publisher;
    @Autowired OutboxStore store;
    @Autowired EventSubscriptions subscriptions;
    @Autowired EventDelivery delivery;
    @Autowired OutboxRelay relay;
    @Autowired OutboxJobs jobs;
    @Autowired JsonMapper json;
    @Autowired TransactionTemplate transactions;
    @Autowired Clock clock;
    @Autowired JdbcClient jdbc;
    @Autowired AsyncTasks async;

    @Autowired
    @Qualifier("probeA") Probe a;

    @Autowired
    @Qualifier("probeB") Probe b;

    @BeforeEach
    @AfterEach
    void clean() {
        async.awaitIdle();
        jdbc.sql("DELETE FROM common.outbox_event").update();
        jdbc.sql("DELETE FROM common.processed_event").update();
        a.reset();
        b.reset();
    }

    @Test
    void committed_reachesEveryConsumer_withoutWaitingForTheTimer() {
        ProbeEvent event = ProbeEvent.of("xin chào");

        publish(event);
        async.awaitIdle();

        assertThat(a.received()).containsExactly(event); // same content after the trip through JSON
        assertThat(b.received()).containsExactly(event);
        assertThat(state(event)).isEqualTo("published|0");
    }

    @Test
    void rolledBack_leavesNoEvent() {
        transactions.executeWithoutResult(
                tx -> {
                    publisher.publish(ProbeEvent.of("never happened"));
                    tx.setRollbackOnly();
                });
        async.awaitIdle();
        jobs.relay();

        assertThat(count("common.outbox_event")).isZero();
        assertThat(a.received()).isEmpty();
    }

    @Test
    void publishedOutsideATransaction_isRefused() {
        assertThatThrownBy(() -> publisher.publish(ProbeEvent.of("alone")))
                .isInstanceOf(IllegalTransactionStateException.class);

        assertThat(count("common.outbox_event")).isZero();
    }

    @Test
    void eventNobodyWants_isNotStored() {
        transactions.executeWithoutResult(
                tx -> publisher.publish(new UnheardEvent(UUID.randomUUID(), clock.instant())));

        assertThat(count("common.outbox_event")).isZero();
    }

    /** Death point 1: after the commit, before anything was delivered. */
    @Test
    void killedRightAfterTheCommit_theTimerDeliversIt() {
        ProbeEvent event = ProbeEvent.of("order placed");
        leaveBehind(event);
        assertThat(a.received()).isEmpty();

        jobs.relay();

        assertThat(a.received()).containsExactly(event);
        assertThat(b.received()).containsExactly(event);
        assertThat(state(event)).isEqualTo("published|0");
    }

    /** Death point 2: one consumer had finished, the event was not marked yet. */
    @Test
    void killedBetweenTwoConsumers_onlyTheMissingOneRuns() {
        ProbeEvent event = ProbeEvent.of("order placed");
        leaveBehind(event);
        delivery.deliver(subscription("probe-a"), event);

        jobs.relay(); // delivered again: at least once

        assertThat(a.received()).containsExactly(event); // but done once
        assertThat(b.received()).containsExactly(event);
        assertThat(state(event)).isEqualTo("published|0");
    }

    /** Two instances of the app, each with its own relay, on one table. */
    @Test
    void twoRelaysAtOnce_neverDoTheSameWorkTwice() throws Exception {
        List<ProbeEvent> events =
                IntStream.range(0, 60).mapToObj(i -> ProbeEvent.of("n" + i)).toList();
        events.forEach(this::leaveBehind);
        OutboxRelay other =
                new OutboxRelay(store, subscriptions, delivery, json, transactions, clock);

        CountDownLatch go = new CountDownLatch(1);
        try (ExecutorService pool = Executors.newFixedThreadPool(2)) {
            List<Future<?>> runs = new ArrayList<>();
            for (OutboxRelay each : List.of(relay, other)) {
                runs.add(
                        pool.submit(
                                () -> {
                                    go.await();
                                    each.drain();
                                    return null;
                                }));
            }
            go.countDown();
            for (Future<?> run : runs) {
                run.get();
            }
        }

        assertThat(a.received()).containsExactlyInAnyOrderElementsOf(events);
        assertThat(b.received()).containsExactlyInAnyOrderElementsOf(events);
        assertThat(
                        jdbc.sql(
                                        "SELECT count(*) FROM common.outbox_event WHERE"
                                                + " published_at IS NULL")
                                .query(Long.class)
                                .single())
                .isZero();
    }

    /** The same delivery arriving twice at the same moment: the mark decides, not luck. */
    @Test
    void sameDeliveryInParallel_isDoneOnce() throws Exception {
        ProbeEvent event = ProbeEvent.of("twice");
        CountDownLatch go = new CountDownLatch(1);
        try (ExecutorService pool = Executors.newVirtualThreadPerTaskExecutor()) {
            List<Future<?>> runs = new ArrayList<>();
            for (int i = 0; i < 8; i++) {
                runs.add(
                        pool.submit(
                                () -> {
                                    go.await();
                                    delivery.deliver(subscription("probe-a"), event);
                                    return null;
                                }));
            }
            go.countDown();
            for (Future<?> run : runs) {
                run.get();
            }
        }

        assertThat(a.received()).containsExactly(event);
    }

    /** TD-16: the cart cannot be emptied, the customer still gets the confirmation. */
    @Test
    void oneConsumerFails_theOtherStillRuns_andOnlyTheFailedOneIsRetried() {
        a.breakDown();
        ProbeEvent event = ProbeEvent.of("order placed");

        publish(event);
        async.awaitIdle();

        assertThat(b.received()).containsExactly(event);
        assertThat(state(event)).isEqualTo("waiting|1");
        assertThat(column(event, "last_error")).isEqualTo("probe-a: IllegalStateException");
        jobs.relay();
        assertThat(state(event)).isEqualTo("waiting|1"); // backing off, not hammered every second

        a.reset();
        makeDue(event);
        jobs.relay();

        assertThat(a.received()).containsExactly(event);
        assertThat(b.received()).containsExactly(event); // not a second time
        assertThat(state(event)).isEqualTo("published|1");
    }

    @Test
    void keepsFailing_isGivenUp_withoutHoldingBackTheOthers() {
        a.breakDown();
        ProbeEvent poison = ProbeEvent.of("poison");
        leaveBehind(poison);
        for (int i = 0; i <= OutboxRelay.BACKOFF.size(); i++) {
            makeDue(poison);
            jobs.relay();
        }
        assertThat(state(poison)).isEqualTo("failed|5");
        a.reset();

        ProbeEvent next = ProbeEvent.of("next");
        publish(next);
        async.awaitIdle();

        assertThat(a.received()).containsExactly(next);
        assertThat(state(poison)).isEqualTo("failed|5");

        // how a person runs it again once the cause is fixed (ADR-0014)
        jdbc.sql(
                        "UPDATE common.outbox_event SET failed_at = NULL, attempts = 0,"
                                + " next_attempt_at = now() WHERE id = ?")
                .param(poison.eventId())
                .update();
        jobs.relay();
        assertThat(a.received()).containsExactly(next, poison);
        assertThat(b.received()).containsExactly(poison, next); // had it long ago
    }

    /** After a rollback to an older version: the event waits instead of vanishing. */
    @Test
    void typeThisVersionDoesNotKnow_waits() {
        UUID id = UUID.randomUUID();
        store.append(id, "FromTheFutureEvent", "{}", null, clock.instant());

        jobs.relay();

        assertThat(state(id)).isEqualTo("waiting|1");
    }

    @Test
    void logsOfAConsumer_carryTheRequestThatCausedTheEvent() {
        ProbeEvent event = ProbeEvent.of("traced");
        MDC.put("requestId", "req-42");
        try {
            leaveBehind(event);
        } finally {
            MDC.remove("requestId");
        }

        jobs.relay();

        assertThat(a.requestIdOf(event)).isEqualTo("req-42");
        assertThat(MDC.get("requestId")).isNull();
    }

    @Test
    void cleanUp_dropsOnlyWhatWasDeliveredMoreThanAWeekAgo() {
        ProbeEvent old = ProbeEvent.of("old");
        ProbeEvent recent = ProbeEvent.of("recent");
        ProbeEvent stuck = ProbeEvent.of("stuck");
        leaveBehind(old);
        leaveBehind(recent);
        jobs.relay();
        a.breakDown();
        leaveBehind(stuck);
        jobs.relay(); // probe-b is done, probe-a is not
        jdbc.sql("UPDATE common.processed_event SET processed_at = now() - interval '8 days'")
                .update();
        jdbc.sql(
                        "UPDATE common.outbox_event SET published_at = now() - interval '8 days'"
                                + " WHERE id = ?")
                .param(old.eventId())
                .update();

        jobs.cleanUp();

        assertThat(jdbc.sql("SELECT id FROM common.outbox_event").query(UUID.class).list())
                .containsExactlyInAnyOrder(recent.eventId(), stuck.eventId());
        // the marks of events still here stay: running 'stuck' again must not repeat probe-b
        assertThat(
                        jdbc.sql("SELECT DISTINCT event_id FROM common.processed_event")
                                .query(UUID.class)
                                .list())
                .containsExactlyInAnyOrder(recent.eventId(), stuck.eventId());
    }

    private void publish(ProbeEvent event) {
        transactions.executeWithoutResult(tx -> publisher.publish(event));
    }

    private void leaveBehind(ProbeEvent event) {
        store.append(
                event.eventId(),
                event.eventType(),
                json.writeValueAsString(event),
                MDC.get("requestId"),
                clock.instant());
    }

    private EventSubscriptions.Subscription subscription(String consumer) {
        return subscriptions.of("ProbeEvent").stream()
                .filter(s -> s.consumer().equals(consumer))
                .findFirst()
                .orElseThrow();
    }

    private void makeDue(ProbeEvent event) {
        jdbc.sql("UPDATE common.outbox_event SET next_attempt_at = ? WHERE id = ?")
                .params(
                        java.sql.Timestamp.from(Instant.now(clock).minusSeconds(1)),
                        event.eventId())
                .update();
    }

    private String state(ProbeEvent event) {
        return state(event.eventId());
    }

    private String state(UUID id) {
        return jdbc.sql(
                        "SELECT CASE WHEN published_at IS NOT NULL THEN 'published' WHEN failed_at"
                                + " IS NOT NULL THEN 'failed' ELSE 'waiting' END || '|' || attempts"
                                + " FROM common.outbox_event WHERE id = ?")
                .param(id)
                .query(String.class)
                .single();
    }

    private String column(ProbeEvent event, String name) {
        return jdbc.sql("SELECT " + name + " FROM common.outbox_event WHERE id = ?")
                .param(event.eventId())
                .query(String.class)
                .single();
    }

    private long count(String table) {
        return jdbc.sql("SELECT count(*) FROM " + table).query(Long.class).single();
    }
}
