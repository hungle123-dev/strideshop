package com.strideshop.inventory.infrastructure.adapter;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.transaction.IllegalTransactionStateException;

import com.strideshop.inventory.application.dto.ReserveStockCommand;
import com.strideshop.inventory.application.dto.ReserveStockCommand.Line;
import com.strideshop.inventory.application.port.driving.CommitReservationUseCase;
import com.strideshop.inventory.application.port.driving.ReserveStockUseCase;
import com.strideshop.inventory.domain.exception.ReservationNotActiveException;
import com.strideshop.inventory.domain.exception.StockShortageException;
import com.strideshop.inventory.domain.exception.StockShortageException.Shortage;
import com.strideshop.inventory.domain.model.StockItem;
import com.strideshop.support.IntegrationTest;

/**
 * INV-01 spike (ADR-0005, docs/perf/reserve-spike.md): the conditional UPDATE never oversells, and
 * locking SKUs in ascending order never deadlocks, on a real PostgreSQL with real concurrency. Not
 * {@code @Transactional}: every reservation commits on its own, as in production.
 */
@IntegrationTest
class StockReservationConcurrencyIT {

    private static final int THREADS = 100;

    @Autowired ReserveStockUseCase reserveStock;
    @Autowired CommitReservationUseCase commitReservation;
    @Autowired StockItemPersistenceAdapter stockItems;
    @Autowired StockReservationJdbcAdapter reservations;
    @Autowired JdbcClient jdbc;

    @AfterEach
    void cleanUp() {
        jdbc.sql("DELETE FROM inventory.reservation").update();
        jdbc.sql("DELETE FROM inventory.inventory_movement").update();
        jdbc.sql("DELETE FROM inventory.stock_item").update();
    }

    @RepeatedTest(3)
    void hundredBuyers_tenPairs_exactlyTenSucceed() throws Exception {
        UUID sku = stock(10);

        long start = System.nanoTime();
        List<Outcome> outcomes = runConcurrently(THREADS, i -> reserve(new Line(sku, 1)));
        Duration elapsed = Duration.ofNanos(System.nanoTime() - start);

        assertThat(outcomes).filteredOn(o -> o == Outcome.RESERVED).hasSize(10);
        assertThat(outcomes).filteredOn(o -> o == Outcome.SHORT).hasSize(THREADS - 10);
        assertThat(reserved(sku)).isEqualTo(10);
        assertThat(movements(sku)).isEqualTo(10);
        System.out.printf(
                "[reserve-spike] %d buyers / 10 pairs: %d ms%n", THREADS, elapsed.toMillis());
    }

    @Test
    void ordersLockingSkusInOppositeOrder_neverDeadlock() throws Exception {
        UUID a = stock(1_000);
        UUID b = stock(1_000);

        long start = System.nanoTime();
        List<Outcome> outcomes =
                runConcurrently(
                        THREADS,
                        i ->
                                i % 2 == 0
                                        ? reserve(new Line(a, 1), new Line(b, 1))
                                        : reserve(new Line(b, 1), new Line(a, 1)));
        Duration elapsed = Duration.ofNanos(System.nanoTime() - start);

        assertThat(outcomes).containsOnly(Outcome.RESERVED);
        assertThat(reserved(a)).isEqualTo(THREADS);
        assertThat(reserved(b)).isEqualTo(THREADS);
        System.out.printf(
                "[reserve-spike] %d two-line orders, opposite order: %d ms%n",
                THREADS, elapsed.toMillis());
    }

    @Test
    void shortLine_rollsBackTheWholeOrder() {
        UUID enough = stock(5);
        UUID empty = stock(0);

        assertThatThrownBy(() -> reserveOrThrow(new Line(enough, 1), new Line(empty, 2)))
                .isInstanceOfSatisfying(
                        StockShortageException.class,
                        e ->
                                assertThat(e.getShortages())
                                        .containsExactly(new Shortage(empty, 2, 0)));
        assertThat(reserved(enough)).isZero();
        assertThat(movements(enough)).isZero();
    }

    @Test
    void unknownSku_isReportedAsShort() {
        UUID unknown = UUID.randomUUID();

        assertThatThrownBy(() -> reserveOrThrow(new Line(unknown, 1)))
                .isInstanceOfSatisfying(
                        StockShortageException.class,
                        e ->
                                assertThat(e.getShortages())
                                        .containsExactly(new Shortage(unknown, 1, 0)));
    }

    @Test
    void reserve_savesHold_andCommitTakesItOutOfStock() {
        UUID sku = stock(5);
        UUID orderId = UUID.randomUUID();
        reserveStock.reserve(new ReserveStockCommand(orderId, List.of(new Line(sku, 2))));

        assertThat(holdStatus(orderId)).isEqualTo("ACTIVE");
        commitReservation.commit(orderId);

        StockItem item = stockItems.findBySkuId(sku).orElseThrow();
        assertThat(item.getOnHand()).isEqualTo(3);
        assertThat(item.getReserved()).isZero();
        assertThat(holdStatus(orderId)).isEqualTo("COMMITTED");
        assertThat(movements(sku)).isEqualTo(2);
        assertThatThrownBy(() -> commitReservation.commit(orderId))
                .isInstanceOf(ReservationNotActiveException.class);
    }

    @Test
    void tryReserve_outsideTransaction_isRefused() {
        UUID sku = stock(1);

        assertThatThrownBy(() -> reservations.tryReserve(sku, 1, UUID.randomUUID()))
                .isInstanceOf(IllegalTransactionStateException.class);
        assertThat(reserved(sku)).isZero();
    }

    @Test
    void database_rejectsOverselling_evenWithoutTheCondition() {
        UUID sku = stock(1);

        assertThatThrownBy(
                        () ->
                                jdbc.sql(
                                                "UPDATE inventory.stock_item SET reserved = 2 WHERE"
                                                        + " sku_id = ?")
                                        .param(sku)
                                        .update())
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("ck_stock_item_available");
    }

    // ---- helpers ----

    private enum Outcome {
        RESERVED,
        SHORT
    }

    private interface Task {
        Outcome run(int index);
    }

    /**
     * Start every task at the same instant on virtual threads; any other exception fails the test.
     */
    private static List<Outcome> runConcurrently(int count, Task task) throws Exception {
        CountDownLatch go = new CountDownLatch(1);
        List<Future<Outcome>> futures = new ArrayList<>();
        try (ExecutorService pool = Executors.newVirtualThreadPerTaskExecutor()) {
            for (int i = 0; i < count; i++) {
                int index = i;
                futures.add(
                        pool.submit(
                                () -> {
                                    go.await();
                                    return task.run(index);
                                }));
            }
            go.countDown();
        }
        List<Outcome> outcomes = new ArrayList<>();
        for (Future<Outcome> future : futures) {
            outcomes.add(future.get());
        }
        return outcomes;
    }

    private void reserveOrThrow(Line... lines) {
        reserveStock.reserve(new ReserveStockCommand(UUID.randomUUID(), List.of(lines)));
    }

    private Outcome reserve(Line... lines) {
        try {
            reserveOrThrow(lines);
            return Outcome.RESERVED;
        } catch (StockShortageException e) {
            return Outcome.SHORT;
        }
    }

    private UUID stock(int onHand) {
        UUID sku = UUID.randomUUID();
        stockItems.save(StockItem.of(sku, onHand));
        return sku;
    }

    private String holdStatus(UUID orderId) {
        return jdbc.sql("SELECT status FROM inventory.reservation WHERE order_id = ?")
                .param(orderId)
                .query(String.class)
                .single();
    }

    private int reserved(UUID sku) {
        return stockItems.findBySkuId(sku).orElseThrow().getReserved();
    }

    private int movements(UUID sku) {
        return jdbc.sql("SELECT count(*) FROM inventory.inventory_movement WHERE sku_id = ?")
                .param(sku)
                .query(Integer.class)
                .single();
    }
}
