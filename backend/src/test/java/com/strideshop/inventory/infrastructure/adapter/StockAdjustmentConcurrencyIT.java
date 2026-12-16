package com.strideshop.inventory.infrastructure.adapter;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.transaction.IllegalTransactionStateException;

import com.strideshop.inventory.application.dto.AdjustStockCommand;
import com.strideshop.inventory.application.dto.ReserveStockCommand;
import com.strideshop.inventory.application.dto.ReserveStockCommand.Line;
import com.strideshop.inventory.application.port.driving.AdjustStockUseCase;
import com.strideshop.inventory.application.port.driving.ReserveStockUseCase;
import com.strideshop.inventory.domain.exception.StockShortageException;
import com.strideshop.inventory.domain.model.StockAdjustment;
import com.strideshop.inventory.domain.model.StockAdjustmentReason;
import com.strideshop.inventory.domain.model.StockItem;
import com.strideshop.support.IntegrationTest;

/**
 * ADM-03 acceptance: admins take stock away while customers reserve it, on a real PostgreSQL and
 * with more requests than database connections. Nothing is promised twice, and the ledger adds up
 * to the stock. Not {@code @Transactional}: every change commits on its own, as in production.
 */
@IntegrationTest
class StockAdjustmentConcurrencyIT {

    private static final int BUYERS = 50;
    private static final int DECREASES = 50;

    @Autowired AdjustStockUseCase adjustStock;
    @Autowired ReserveStockUseCase reserveStock;
    @Autowired StockItemPersistenceAdapter stockItems;
    @Autowired StockAdjustmentJdbcAdapter adjustments;
    @Autowired JdbcClient jdbc;

    private final UUID admin = UUID.randomUUID();
    private UUID sku;

    /** As a new size starts: nothing on hand, an empty ledger. */
    @BeforeEach
    void emptyStock() {
        sku = UUID.randomUUID();
        stockItems.save(StockItem.of(sku, 0));
    }

    @AfterEach
    void cleanUp() {
        jdbc.sql("DELETE FROM inventory.reservation").update();
        jdbc.sql("DELETE FROM inventory.inventory_movement").update();
        jdbc.sql("DELETE FROM inventory.stock_item").update();
    }

    /** 100 requests want one pair each, there are 60: exactly 60 get one, whoever they are. */
    @RepeatedTest(3)
    void buyersAndDecreases_shareWhatIsThere_neverMore() throws Exception {
        receive(60);

        List<Boolean> answers =
                runAtOnce(BUYERS + DECREASES, i -> i % 2 == 0 ? reserveOne() : change(-1));

        long bought = count(answers, 0);
        long removed = count(answers, 1);
        assertThat(bought + removed).isEqualTo(60);
        StockItem stock = stock();
        assertThat(stock.available()).isZero();
        assertThat(stock.getReserved()).isEqualTo((int) bought);
        assertThat(stock.getOnHand()).isEqualTo(60 - (int) removed);
        assertLedgerMatches(stock);
    }

    /** Increases always win through, and no update overwrites another. */
    @Test
    void increasesAndDecreases_noneIsLost() throws Exception {
        receive(10);

        List<Boolean> answers = runAtOnce(100, i -> change(i % 2 == 0 ? 2 : -1));

        long increases = count(answers, 0);
        long decreases = count(answers, 1);
        assertThat(increases).isEqualTo(50);
        StockItem stock = stock();
        assertThat(stock.getOnHand()).isEqualTo(10 + 2 * 50 - (int) decreases);
        assertLedgerMatches(stock);
    }

    @Test
    void decrease_downToWhatIsReserved_isAllowed_oneMoreIsNot() {
        receive(10);
        for (int i = 0; i < 8; i++) {
            assertThat(reserveOne()).isTrue();
        }

        assertThatThrownBy(() -> adjust(-3))
                .isInstanceOfSatisfying(
                        StockShortageException.class,
                        e ->
                                assertThat(e.getShortages())
                                        .containsExactly(
                                                new StockShortageException.Shortage(sku, 3, 2)));
        assertThat(stock().getOnHand()).isEqualTo(10);

        adjust(-2);
        assertThat(stock().getOnHand()).isEqualTo(8);
        assertThat(stock().available()).isZero();
        assertLedgerMatches(stock());
    }

    @Test
    void outsideATransaction_isRefused() {
        StockAdjustment adjustment =
                StockAdjustment.of(sku, StockAdjustmentReason.RECEIVE, 1, "note");

        assertThatThrownBy(() -> adjustments.adjust(adjustment, admin))
                .isInstanceOf(IllegalTransactionStateException.class);
        assertThat(stock().getOnHand()).isZero();
    }

    @Test
    void database_wantsToKnowWhoAndWhy() {
        for (String columns : List.of("'someone', NULL", "'someone', ' '", "NULL, 'why'")) {
            assertThatThrownBy(
                            () ->
                                    jdbc.sql(
                                                    "INSERT INTO inventory.inventory_movement"
                                                        + " (sku_id, delta_on_hand, delta_reserved,"
                                                        + " reason, actor, note) VALUES (?, 1, 0,"
                                                        + " 'ADJUST', "
                                                            + columns
                                                            + ")")
                                            .param(sku)
                                            .update())
                    .isInstanceOf(DataIntegrityViolationException.class)
                    .hasMessageContaining("ck_inventory_movement_by_hand");
        }
    }

    // ---- helpers ----

    private interface Task {
        boolean run(int index);
    }

    /** Starts every task at the same instant; an unexpected exception fails the test. */
    private static List<Boolean> runAtOnce(int count, Task task) throws Exception {
        CountDownLatch go = new CountDownLatch(1);
        List<Future<Boolean>> futures = new ArrayList<>();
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
        List<Boolean> answers = new ArrayList<>();
        for (Future<Boolean> future : futures) {
            answers.add(future.get());
        }
        return answers;
    }

    /** How many of the even (0) or odd (1) tasks succeeded. */
    private static long count(List<Boolean> answers, int parity) {
        long succeeded = 0;
        for (int i = parity; i < answers.size(); i += 2) {
            succeeded += answers.get(i) ? 1 : 0;
        }
        return succeeded;
    }

    private boolean reserveOne() {
        try {
            reserveStock.reserve(
                    new ReserveStockCommand(UUID.randomUUID(), List.of(new Line(sku, 1))));
            return true;
        } catch (StockShortageException e) {
            return false;
        }
    }

    private boolean change(int delta) {
        try {
            adjust(delta);
            return true;
        } catch (StockShortageException e) {
            return false;
        }
    }

    private void adjust(int delta) {
        adjustStock.execute(
                new AdjustStockCommand(admin, sku, StockAdjustmentReason.ADJUST, delta, "count"));
    }

    private void receive(int quantity) {
        adjustStock.execute(
                new AdjustStockCommand(
                        admin, sku, StockAdjustmentReason.RECEIVE, quantity, "first lot"));
    }

    private StockItem stock() {
        return stockItems.findBySkuId(sku).orElseThrow();
    }

    /** Replaying the ledger from zero gives the numbers in stock_item. */
    private void assertLedgerMatches(StockItem stock) {
        assertThat(sum("delta_on_hand")).isEqualTo(stock.getOnHand());
        assertThat(sum("delta_reserved")).isEqualTo(stock.getReserved());
    }

    private int sum(String column) {
        return jdbc.sql(
                        "SELECT coalesce(sum("
                                + column
                                + "), 0) FROM inventory.inventory_movement WHERE sku_id = ?")
                .param(sku)
                .query(Integer.class)
                .single();
    }
}
