package com.strideshop.common.messaging.outbox;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.awaitility.Awaitility.await;

import java.time.Clock;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.stream.IntStream;

import org.awaitility.core.ThrowingRunnable;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageBuilder;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.rabbit.core.RabbitAdmin;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.transaction.IllegalTransactionStateException;
import org.springframework.transaction.support.TransactionTemplate;
import org.testcontainers.rabbitmq.RabbitMQContainer;

import com.strideshop.common.domain.event.DomainEventPublisher;
import com.strideshop.support.AsyncTasks;
import com.strideshop.support.IntegrationTest;
import com.strideshop.support.ProbeEvents.Probe;
import com.strideshop.support.ProbeEvents.ProbeEvent;
import com.strideshop.support.ProbeEvents.UnheardEvent;

import io.micrometer.core.instrument.MeterRegistry;
import tools.jackson.databind.json.JsonMapper;

/**
 * EVT-01 and EVT-02 on PostgreSQL and RabbitMQ: an event is never lost and its work is done once,
 * wherever the app dies (M6 plan D-2..D-6, ADR-0014, ADR-0015). {@link #leaveBehind} writes the row
 * without the signal that follows a commit: exactly what a process killed right after the commit
 * leaves in the table.
 */
@IntegrationTest
class OutboxIT {

    @Autowired DomainEventPublisher publisher;
    @Autowired OutboxStore store;
    @Autowired EventSubscriptions subscriptions;
    @Autowired EventDelivery delivery;
    @Autowired OutboxRelay relay;
    @Autowired OutboxJobs jobs;
    @Autowired EventBroker broker;
    @Autowired OutboxProperties properties;
    @Autowired RabbitAdmin rabbit;
    @Autowired RetiredQueues retiredQueues;
    @Autowired RabbitTemplate template;
    @Autowired RabbitMQContainer container;
    @Autowired MeterRegistry meters;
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
        a.reset(); // a retry still on its way now succeeds instead of coming back
        b.reset();
        jdbc.sql("DELETE FROM common.outbox_event").update();
        for (String probe : List.of("probe-a", "probe-b")) {
            rabbit.purgeQueue(EventTopology.queueOf(probe));
            rabbit.purgeQueue(EventTopology.failedQueueOf(probe));
        }
        properties
                .getRetryDelays()
                .forEach(delay -> rabbit.purgeQueue(EventTopology.retryOf(delay)));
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
        async.awaitIdle();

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
        async.awaitIdle();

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
        OutboxRelay other = new OutboxRelay(store, broker, properties, transactions, clock);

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
        async.awaitIdle();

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
        eventually(() -> assertThat(b.received()).containsExactly(event));
        eventually(() -> assertThat(a.attempts()).isGreaterThanOrEqualTo(2));
        a.repair();
        async.awaitIdle();

        assertThat(a.received()).containsExactly(event);
        assertThat(b.received()).containsExactly(event); // not a second time
        assertThat(b.attempts()).isEqualTo(1);
        assertThat(waiting(EventTopology.failedQueueOf("probe-a"))).isZero();
    }

    /** D-6: five failures, then the failed queue; the events behind it are not held back. */
    @Test
    void keepsFailing_goesToTheFailedQueue_andCanBeRunAgain() throws Exception {
        double before = meters.counter("events.failed", "consumer", "probe-a").count();
        a.breakDown();
        ProbeEvent poison = ProbeEvent.of("poison");
        publish(poison);
        eventually(() -> assertThat(waiting(EventTopology.failedQueueOf("probe-a"))).isEqualTo(1));
        assertThat(a.attempts()).isEqualTo(5);
        assertThat(meters.counter("events.failed", "consumer", "probe-a").count())
                .isEqualTo(before + 1);

        a.repair();
        ProbeEvent next = ProbeEvent.of("next");
        publish(next);
        eventually(() -> assertThat(a.received()).containsExactly(next));

        // what the runbook does with a shovel: move it back to the queue it came from
        Message failed = template.receive(EventTopology.failedQueueOf("probe-a"), 5000);
        assertThat(failed).isNotNull();
        assertThat(failed.getMessageProperties().getHeaders())
                .containsEntry(EventBroker.ERROR, "IllegalStateException")
                .doesNotContainKey(EventBroker.FAILURES); // five fresh attempts
        template.send("", EventTopology.queueOf("probe-a"), failed);
        eventually(() -> assertThat(a.received()).containsExactly(next, poison));
        assertThat(b.received()).containsExactly(poison, next); // had it long ago
    }

    /** Acceptance of EVT-02: broker off, ten orders, broker on, all ten handled. */
    @Test
    void brokerDown_eventsWait_andAllArriveWhenItIsBack() throws Exception {
        List<ProbeEvent> events =
                IntStream.range(0, 10).mapToObj(i -> ProbeEvent.of("order " + i)).toList();
        rabbitmqctl("stop_app");
        try {
            events.forEach(this::publish); // the business transaction does not notice
            awaitRelay();
            for (int i = 0; i < 7; i++) {
                jobs.relay(); // more often than the number of attempts a bad event gets
            }
            assertThat(events).allSatisfy(e -> assertThat(state(e)).isEqualTo("waiting|0"));
            assertThat(new OutboxMetrics(store, clock).lagSeconds()).isPositive();
        } finally {
            rabbitmqctl("start_app");
        }

        eventually(
                () -> {
                    jobs.relay();
                    assertThat(events).allSatisfy(e -> assertThat(state(e)).startsWith("pub"));
                });
        eventually(
                () -> {
                    assertThat(a.received()).containsExactlyInAnyOrderElementsOf(events);
                    assertThat(b.received()).containsExactlyInAnyOrderElementsOf(events);
                });
        assertThat(new OutboxMetrics(store, clock).lagSeconds()).isZero();
    }

    /** A message redelivered by the broker, for example because the app died before its ack. */
    @Test
    void brokerDeliversTwice_isDoneOnce() {
        ProbeEvent event = ProbeEvent.of("redelivered");
        OutboxEvent row =
                new OutboxEvent(
                        event.eventId(),
                        event.eventType(),
                        json.writeValueAsString(event),
                        null,
                        0);

        broker.publish(row);
        broker.publish(row);

        ProbeEvent last = ProbeEvent.of("last");
        publish(last);
        eventually(() -> assertThat(a.received()).containsExactly(event, last));
    }

    /** No queue is bound to this type: it waits instead of vanishing. */
    @Test
    void typeNoQueueTakes_waits() {
        UUID id = UUID.randomUUID();
        store.append(id, "FromTheFutureEvent", "{}", null, clock.instant());

        jobs.relay();

        assertThat(state(id)).isEqualTo("waiting|1");
    }

    /** After a rollback to an older version: the broker still has messages of the newer one. */
    @Test
    void typeThisVersionCannotRead_goesToTheFailedQueue() {
        Message message =
                MessageBuilder.withBody("{}".getBytes())
                        .setMessageId(UUID.randomUUID().toString())
                        .setType("FromTheFutureEvent")
                        .build();

        template.send("", EventTopology.queueOf("probe-a"), message);

        eventually(() -> assertThat(waiting(EventTopology.failedQueueOf("probe-a"))).isEqualTo(1));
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
        async.awaitIdle();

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
        async.awaitIdle();
        a.breakDown();
        leaveBehind(stuck);
        jobs.relay(); // probe-b is done, probe-a is not
        eventually(() -> assertThat(b.received()).contains(stuck));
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
        // REV-07 A-5: a week-old mark stays, a second copy of 'old' may still sit in a queue
        assertThat(processedEvents())
                .containsExactlyInAnyOrder(old.eventId(), recent.eventId(), stuck.eventId());

        jdbc.sql("UPDATE common.processed_event SET processed_at = now() - interval '31 days'")
                .update();
        jobs.cleanUp();

        // after 30 days it goes, except for events still here: running 'stuck' again must not
        // repeat probe-b
        assertThat(processedEvents()).containsExactlyInAnyOrder(recent.eventId(), stuck.eventId());
    }

    /**
     * REV-07 A-1: a consumer that was removed from the code leaves its queue and binding on the
     * broker, which go on filling with messages nobody reads. Its queue goes; its failed queue goes
     * only when empty, because what is in it waits for a person.
     */
    @Test
    void retiredConsumersQueues_areRemoved_theirFailedQueueOnlyWhenEmpty() {
        String consumer = RetiredQueues.CONSUMERS.getFirst();
        String queue = EventTopology.queueOf(consumer);
        String failed = EventTopology.failedQueueOf(consumer);
        rabbit.declareQueue(new Queue(queue));
        rabbit.declareQueue(new Queue(failed));
        template.convertAndSend("", failed, "waiting for a person");
        eventually(() -> assertThat(waiting(failed)).isOne());

        retiredQueues.removeAll();

        assertThat(rabbit.getQueueInfo(queue)).isNull();
        assertThat(waiting(failed)).isOne();

        rabbit.purgeQueue(failed);
        retiredQueues.removeAll();

        assertThat(rabbit.getQueueInfo(failed)).isNull();
    }

    private List<UUID> processedEvents() {
        return jdbc.sql("SELECT DISTINCT event_id FROM common.processed_event")
                .query(UUID.class)
                .list();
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
        return subscriptions.of(consumer, "ProbeEvent");
    }

    private static void eventually(ThrowingRunnable assertion) {
        await().atMost(Duration.ofSeconds(30))
                .pollInterval(Duration.ofMillis(50))
                .untilAsserted(assertion);
    }

    /** The relay runs started by the commits above are over (they cannot reach the broker). */
    private void awaitRelay() {
        async.awaitIdle();
    }

    private long waiting(String queue) {
        return rabbit.getQueueInfo(queue).getMessageCount();
    }

    private void rabbitmqctl(String command) throws Exception {
        assertThat(container.execInContainer("rabbitmqctl", command).getExitCode()).isZero();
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

    private long count(String table) {
        return jdbc.sql("SELECT count(*) FROM " + table).query(Long.class).single();
    }
}
