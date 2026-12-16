package com.strideshop.ordering.infrastructure.adapter;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.stream.LongStream;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.transaction.IllegalTransactionStateException;
import org.springframework.transaction.support.TransactionTemplate;

import com.strideshop.ordering.domain.model.OrderNumber;
import com.strideshop.support.IntegrationTest;

/**
 * ORD-12 (TD-11): one counter row per year, taken in the placing transaction. Each test uses its
 * own far-off year so it never meets the rows the checkout tests write for the current year.
 */
@IntegrationTest
class OrderNumberCounterAdapterIT {

    private static final ZoneId VIETNAM = ZoneId.of("Asia/Ho_Chi_Minh");
    private static final int RACERS = 20;

    @Autowired JdbcClient jdbc;
    @Autowired TransactionTemplate tx;
    @Autowired OrderNumberCounterAdapter bean;

    @AfterEach
    void forgetTestYears() {
        jdbc.sql("DELETE FROM ordering.order_number_counter WHERE year >= 2090").update();
    }

    @Test
    void newYearsEveEveningInUtc_isAlreadyTheFirstOrderOfNextYearInVietnam() {
        // 18:00 UTC on 31 December is 01:00 on 1 January in Vietnam
        OrderNumber number = tx.execute(s -> adapter("2098-12-31T18:00:00Z").next());

        assertThat(number.value()).isEqualTo("SS-2099-000001");
    }

    @Test
    void eachCallInAYear_isTheNextNumber_andANewYearStartsAgainAtOne() {
        List<String> numbers =
                tx.execute(
                        s ->
                                List.of(
                                        adapter("2090-06-01T00:00:00Z").next().value(),
                                        adapter("2090-06-01T00:00:00Z").next().value(),
                                        adapter("2091-01-01T00:00:00Z").next().value(),
                                        adapter("2090-12-01T00:00:00Z").next().value()));

        assertThat(numbers)
                .containsExactly(
                        "SS-2090-000001", "SS-2090-000002", "SS-2091-000001", "SS-2090-000003");
    }

    @Test
    void aCheckoutThatRollsBack_givesItsNumberBack_soTheYearHasNoGaps() {
        OrderNumberCounterAdapter adapter = adapter("2092-03-01T00:00:00Z");
        tx.executeWithoutResult(s -> adapter.next()); // 000001, committed

        OrderNumber lost =
                tx.execute(
                        s -> {
                            OrderNumber taken = adapter.next();
                            s.setRollbackOnly(); // the order failed after taking its number
                            return taken;
                        });
        OrderNumber next = tx.execute(s -> adapter.next());

        assertThat(lost.value()).isEqualTo("SS-2092-000002");
        assertThat(next).isEqualTo(lost);
    }

    /**
     * {@value #RACERS} checkouts take a number at the same instant, each in its own transaction and
     * holding it briefly as a real checkout would: the row lock makes them queue, so the numbers
     * are exactly 1..{@value #RACERS}, none twice, none skipped.
     */
    @Test
    void checkoutsAtTheSameInstant_getConsecutiveNumbers_neverTheSameOne() throws Exception {
        OrderNumberCounterAdapter adapter = adapter("2093-05-01T00:00:00Z");
        CountDownLatch go = new CountDownLatch(1);
        List<Future<Long>> futures = new ArrayList<>();
        try (ExecutorService pool = Executors.newVirtualThreadPerTaskExecutor()) {
            for (int i = 0; i < RACERS; i++) {
                futures.add(
                        pool.submit(
                                () -> {
                                    go.await();
                                    return tx.execute(
                                            s -> {
                                                OrderNumber number = adapter.next();
                                                pause(); // the rest of the checkout
                                                return sequenceOf(number);
                                            });
                                }));
            }
            go.countDown();
        }
        List<Long> numbers = new ArrayList<>();
        for (Future<Long> future : futures) {
            numbers.add(future.get());
        }

        assertThat(numbers)
                .containsExactlyInAnyOrderElementsOf(
                        LongStream.rangeClosed(1, RACERS).boxed().toList());
    }

    @Test
    void theMillionthOrderOfAYear_fails_andLeavesTheCounterAsItWas() {
        jdbc.sql("INSERT INTO ordering.order_number_counter VALUES (2094, ?)")
                .param(OrderNumber.MAX_SEQUENCE)
                .update();

        assertThatThrownBy(() -> tx.execute(s -> adapter("2094-07-01T00:00:00Z").next()))
                .isInstanceOf(IllegalArgumentException.class);
        assertThat(
                        jdbc.sql(
                                        "SELECT last_number FROM ordering.order_number_counter"
                                                + " WHERE year = 2094")
                                .query(Long.class)
                                .single())
                .isEqualTo(OrderNumber.MAX_SEQUENCE);
    }

    @Test
    void outsideAPlacingTransaction_isRefused() {
        // committed on its own, a number would be lost whenever the order then failed
        assertThatThrownBy(() -> bean.next()).isInstanceOf(IllegalTransactionStateException.class);
    }

    private OrderNumberCounterAdapter adapter(String instant) {
        return new OrderNumberCounterAdapter(
                jdbc, Clock.fixed(Instant.parse(instant), ZoneOffset.UTC), VIETNAM);
    }

    private static long sequenceOf(OrderNumber number) {
        return Long.parseLong(number.value().substring(8));
    }

    private static void pause() {
        try {
            Thread.sleep(10);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
