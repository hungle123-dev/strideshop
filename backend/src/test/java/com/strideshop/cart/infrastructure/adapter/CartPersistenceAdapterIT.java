package com.strideshop.cart.infrastructure.adapter;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.util.UUID;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.transaction.support.TransactionTemplate;

import com.strideshop.cart.application.dto.CartContentsView;
import com.strideshop.cart.application.dto.CartItemView;
import com.strideshop.cart.domain.model.Cart;
import com.strideshop.cart.domain.model.CartLine;
import com.strideshop.support.IntegrationTest;

/**
 * Cart ↔ {@code cart.cart}/{@code cart.cart_line}. Not {@code @Transactional}: every save commits,
 * so the deferred {@code uk_cart_line_sku} is really checked when a middle line is removed and the
 * lines after it shift up. Touches only the cart schema and cleans up after itself.
 */
@IntegrationTest
class CartPersistenceAdapterIT {

    private static final Instant T0 = Instant.parse("2026-12-11T00:00:00Z");

    @Autowired CartPersistenceAdapter carts;
    @Autowired JdbcTemplate jdbc;
    @Autowired TransactionTemplate transactions;

    private final UUID a = UUID.randomUUID();
    private final UUID b = UUID.randomUUID();
    private final UUID c = UUID.randomUUID();

    @AfterEach
    void cleanUp() {
        jdbc.update("DELETE FROM cart.cart");
    }

    @Test
    void save_thenFind_keepsLinesInOrderAdded() {
        Cart cart = Cart.forGuest(T0);
        cart.addItem(c, 1, T0);
        cart.addItem(a, 2, T0);
        cart.addItem(b, 3, T0);

        carts.save(cart);
        Cart found = carts.findById(cart.getId()).orElseThrow();

        assertThat(found.getLines())
                .containsExactly(new CartLine(c, 1), new CartLine(a, 2), new CartLine(b, 3));
        assertThat(found.isGuest()).isTrue();
        assertThat(found.getUpdatedAt()).isEqualTo(T0);
    }

    @Test
    void save_afterRemovingMiddleLineAndChangingQuantity_storesNewState() {
        Cart cart = Cart.forGuest(T0);
        cart.addItem(a, 1, T0);
        cart.addItem(b, 1, T0);
        cart.addItem(c, 1, T0);
        carts.save(cart);

        Cart loaded = carts.findById(cart.getId()).orElseThrow();
        Instant later = T0.plusSeconds(60);
        loaded.removeItem(b, later);
        loaded.changeQuantity(c, 4, later);
        carts.save(loaded);

        Cart found = carts.findById(cart.getId()).orElseThrow();
        assertThat(found.getLines()).containsExactly(new CartLine(a, 1), new CartLine(c, 4));
        assertThat(found.getUpdatedAt()).isEqualTo(later);
        assertThat(
                        jdbc.queryForList(
                                "SELECT position FROM cart.cart_line WHERE cart_id = ?"
                                        + " ORDER BY position",
                                Integer.class,
                                cart.getId()))
                .containsExactly(0, 1);
    }

    @Test
    void findById_unknown_isEmpty() {
        assertThat(carts.findById(UUID.randomUUID())).isEmpty();
    }

    /**
     * ORD-11: checkout reads the lines and the version together, and every change to the cart gives
     * it a new version, so an order can name exactly the contents it bought.
     */
    @Test
    void findContents_linesInOrderWithTheVersion_aNewVersionAfterEveryChange() {
        Cart cart = Cart.forGuest(T0);
        cart.addItem(b, 2, T0);
        cart.addItem(a, 1, T0);
        carts.save(cart);

        CartContentsView first = carts.findContents(cart.getId()).orElseThrow();
        assertThat(first.items()).containsExactly(new CartItemView(b, 2), new CartItemView(a, 1));

        Cart loaded = carts.findById(cart.getId()).orElseThrow();
        loaded.changeQuantity(a, 3, T0.plusSeconds(60));
        carts.save(loaded);

        CartContentsView second = carts.findContents(cart.getId()).orElseThrow();
        assertThat(second.items()).containsExactly(new CartItemView(b, 2), new CartItemView(a, 3));
        assertThat(second.version()).isGreaterThan(first.version());
    }

    @Test
    void findContents_unknown_isEmpty() {
        assertThat(carts.findContents(UUID.randomUUID())).isEmpty();
    }

    /**
     * TD-08: two tabs change the same cart at the same time. Both read version 0; the first commit
     * wins, the second fails with an optimistic lock error (409 at the web layer) instead of
     * silently overwriting the first change.
     */
    @Test
    void twoOverlappingTransactions_secondWriterFails_firstChangeIsKept() {
        Cart cart = Cart.forGuest(T0);
        cart.addItem(a, 1, T0);
        carts.save(cart);

        assertThatThrownBy(
                        () ->
                                transactions.executeWithoutResult(
                                        status -> {
                                            Cart slow = carts.findById(cart.getId()).orElseThrow();
                                            addInOtherTab(cart.getId(), b); // commits first
                                            slow.addItem(c, 1, T0);
                                            carts.save(slow);
                                        }))
                .isInstanceOf(ObjectOptimisticLockingFailureException.class);

        assertThat(carts.findById(cart.getId()).orElseThrow().getLines())
                .containsExactly(new CartLine(a, 1), new CartLine(b, 1));
    }

    /** CART-05: the guest cart must not disappear together with a pair added a moment ago. */
    @Test
    void delete_ofACartAnotherTabJustChanged_fails_andKeepsIt() {
        Cart cart = Cart.forGuest(T0);
        cart.addItem(a, 1, T0);
        carts.save(cart);

        assertThatThrownBy(
                        () ->
                                transactions.executeWithoutResult(
                                        status -> {
                                            Cart read = carts.findById(cart.getId()).orElseThrow();
                                            addInOtherTab(cart.getId(), b); // commits first
                                            carts.delete(read);
                                        }))
                .isInstanceOf(OptimisticLockingFailureException.class);

        assertThat(carts.findById(cart.getId()).orElseThrow().getLines()).hasSize(2);
    }

    @Test
    void secondCartOfACustomer_isReportedLikeALostRace() {
        UUID customer = UUID.randomUUID();
        Cart first = Cart.forCustomer(customer, T0);
        carts.save(first);

        assertThatThrownBy(() -> carts.save(Cart.forCustomer(customer, T0)))
                .isInstanceOf(OptimisticLockingFailureException.class);
        assertThat(carts.findByCustomerId(customer).orElseThrow().getId()).isEqualTo(first.getId());
    }

    /** Its own thread, so its own transaction that commits before the caller's. */
    private void addInOtherTab(UUID cartId, UUID sku) {
        try (ExecutorService otherTab = Executors.newSingleThreadExecutor()) {
            otherTab.submit(
                            () ->
                                    transactions.executeWithoutResult(
                                            status -> {
                                                Cart fast = carts.findById(cartId).orElseThrow();
                                                fast.addItem(sku, 1, T0);
                                                carts.save(fast);
                                            }))
                    .get();
        } catch (InterruptedException | ExecutionException e) {
            throw new IllegalStateException(e);
        }
    }
}
