package com.strideshop.cart.infrastructure.adapter;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.transaction.support.TransactionTemplate;

import com.strideshop.support.IntegrationTest;

@IntegrationTest
class WishlistJdbcAdapterIT {
    @Autowired WishlistJdbcAdapter lists;
    @Autowired JdbcClient jdbc;
    @Autowired TransactionTemplate transactions;

    @Test
    void simultaneousMerges_keepAllCodesAndOriginalSaveTime() throws Exception {
        UUID account = UUID.randomUUID();
        Instant now = Instant.parse("2026-12-20T00:00:00Z");
        CountDownLatch ready = new CountDownLatch(2);
        try (var pool = Executors.newVirtualThreadPerTaskExecutor()) {
            lists.insert(account, List.of("EVO1"), now.minusSeconds(60));
            var first =
                    pool.submit(
                            () -> {
                                ready.countDown();
                                assertThat(ready.await(5, TimeUnit.SECONDS)).isTrue();
                                transactions.executeWithoutResult(
                                        tx ->
                                                lists.insert(
                                                        account,
                                                        List.of("EVO1", "EVO2", "EVO3"),
                                                        now));
                                return null;
                            });
            var second =
                    pool.submit(
                            () -> {
                                ready.countDown();
                                assertThat(ready.await(5, TimeUnit.SECONDS)).isTrue();
                                transactions.executeWithoutResult(
                                        tx ->
                                                lists.insert(
                                                        account,
                                                        List.of("EVO3", "EVO2", "EVO4"),
                                                        now));
                                return null;
                            });
            first.get(15, TimeUnit.SECONDS);
            second.get(15, TimeUnit.SECONDS);

            assertThat(lists.load(account).colorwayCodes())
                    .containsExactly("EVO2", "EVO3", "EVO4", "EVO1");
            assertThat(
                            jdbc.sql("SELECT count(*) FROM cart.wishlist_item WHERE account_id = ?")
                                    .param(account)
                                    .query(Integer.class)
                                    .single())
                    .isEqualTo(4);
        } finally {
            jdbc.sql("DELETE FROM cart.wishlist_item WHERE account_id = ?").param(account).update();
        }
    }
}
