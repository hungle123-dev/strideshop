package com.strideshop.cart.domain.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import com.strideshop.cart.domain.exception.CartItemNotFoundException;
import com.strideshop.common.domain.error.DomainException;

/** FR-CART-01, FR-CART-02, FR-CART-04. */
class CartTest {

    private static final Instant NOW = Instant.parse("2026-12-10T10:00:00Z");
    private static final Instant LATER = NOW.plus(Duration.ofMinutes(5));

    private final UUID a = UUID.randomUUID();
    private final UUID b = UUID.randomUUID();

    private static String codeOf(Throwable e) {
        return ((DomainException) e).getCode();
    }

    @Nested
    class Creating {
        @Test
        void guestCart_isEmpty_withoutCustomer() {
            Cart cart = Cart.forGuest(NOW);

            assertThat(cart.getId()).isNotNull();
            assertThat(cart.getCustomerId()).isNull();
            assertThat(cart.isGuest()).isTrue();
            assertThat(cart.getLines()).isEmpty();
            assertThat(cart.totalQuantity()).isZero();
            assertThat(cart.getUpdatedAt()).isEqualTo(NOW);
        }

        @Test
        void customerCart_knowsItsOwner() {
            UUID customer = UUID.randomUUID();

            Cart cart = Cart.forCustomer(customer, NOW);

            assertThat(cart.getCustomerId()).isEqualTo(customer);
            assertThat(cart.isGuest()).isFalse();
        }
    }

    @Nested
    class Adding {
        @Test
        void newSku_addsLine_inInsertionOrder() {
            Cart cart = Cart.forGuest(NOW);

            cart.addItem(b, 1, LATER);
            cart.addItem(a, 2, LATER);

            assertThat(cart.getLines()).containsExactly(new CartLine(b, 1), new CartLine(a, 2));
            assertThat(cart.totalQuantity()).isEqualTo(3);
            assertThat(cart.getUpdatedAt()).isEqualTo(LATER);
        }

        @Test
        void sameSku_accumulates() {
            Cart cart = Cart.forGuest(NOW);

            cart.addItem(a, 2, NOW);
            cart.addItem(a, 3, NOW);

            assertThat(cart.getLines()).containsExactly(new CartLine(a, 5));
            assertThat(cart.quantityOf(a)).isEqualTo(5);
        }

        @Test
        void exceedingFivePerSku_isRejected_andCartUnchanged() {
            Cart cart = Cart.forGuest(NOW);
            cart.addItem(a, 4, NOW);

            assertThatThrownBy(() -> cart.addItem(a, 2, LATER))
                    .satisfies(e -> assertThat(codeOf(e)).isEqualTo("CART_LINE_LIMIT_EXCEEDED"));
            assertThat(cart.quantityOf(a)).isEqualTo(4);
            assertThat(cart.getUpdatedAt()).isEqualTo(NOW);
        }

        @ParameterizedTest
        @ValueSource(ints = {0, -1})
        void nonPositiveQuantity_isRejected(int qty) {
            Cart cart = Cart.forGuest(NOW);

            assertThatThrownBy(() -> cart.addItem(a, qty, NOW))
                    .isInstanceOf(IllegalArgumentException.class);
            assertThat(cart.getLines()).isEmpty();
        }

        @Test
        void skuIsRequired_soSizeMustBeChosen() {
            // SKU là một colorway ở một cỡ: không có SKU nghĩa là chưa chọn cỡ (FR-CART-02).
            Cart cart = Cart.forGuest(NOW);

            assertThatThrownBy(() -> cart.addItem(null, 1, NOW))
                    .isInstanceOf(IllegalArgumentException.class);
        }
    }

    @Nested
    class Changing {
        @Test
        void changeQuantity_setsExactValue() {
            Cart cart = Cart.forGuest(NOW);
            cart.addItem(a, 1, NOW);

            cart.changeQuantity(a, 5, LATER);

            assertThat(cart.quantityOf(a)).isEqualTo(5);
            assertThat(cart.getUpdatedAt()).isEqualTo(LATER);
        }

        @Test
        void changeQuantity_keepsLinePosition() {
            Cart cart = Cart.forGuest(NOW);
            cart.addItem(a, 1, NOW);
            cart.addItem(b, 1, NOW);

            cart.changeQuantity(a, 3, NOW);

            assertThat(cart.getLines()).extracting(CartLine::skuId).containsExactly(a, b);
        }

        @Test
        void changeQuantity_validatesLimits() {
            Cart cart = Cart.forGuest(NOW);
            cart.addItem(a, 1, NOW);

            assertThatThrownBy(() -> cart.changeQuantity(a, 6, NOW))
                    .satisfies(e -> assertThat(codeOf(e)).isEqualTo("CART_LINE_LIMIT_EXCEEDED"));
            assertThatThrownBy(() -> cart.changeQuantity(a, 0, NOW))
                    .isInstanceOf(IllegalArgumentException.class);
            assertThat(cart.quantityOf(a)).isEqualTo(1);
        }

        @Test
        void changeQuantity_ofMissingSku_isNotFound() {
            Cart cart = Cart.forGuest(NOW);

            assertThatThrownBy(() -> cart.changeQuantity(a, 1, NOW))
                    .isInstanceOf(CartItemNotFoundException.class)
                    .satisfies(e -> assertThat(codeOf(e)).isEqualTo("CART_ITEM_NOT_FOUND"));
        }

        @Test
        void removeItem_isIdempotent() {
            Cart cart = Cart.forGuest(NOW);
            cart.addItem(a, 1, NOW);
            cart.addItem(b, 1, NOW);

            assertThat(cart.removeItem(a, LATER)).isTrue();
            assertThat(cart.removeItem(a, LATER)).isFalse();
            assertThat(cart.getLines()).containsExactly(new CartLine(b, 1));
            assertThat(cart.quantityOf(a)).isZero();
        }

        /** TD-17: two pairs bought, the third and the other model were added after ordering. */
        @Test
        void takeOut_removesWhatWasBought_keepsWhatCameLater() {
            Cart cart = Cart.forGuest(NOW);
            cart.addItem(a, 3, NOW);
            cart.addItem(b, 1, NOW);

            cart.takeOut(a, 2, LATER);

            assertThat(cart.getLines()).containsExactly(new CartLine(a, 1), new CartLine(b, 1));
            assertThat(cart.getUpdatedAt()).isEqualTo(LATER);
        }

        @Test
        void takeOut_everythingOrMore_removesTheLine() {
            Cart cart = Cart.forGuest(NOW);
            cart.addItem(a, 2, NOW);
            cart.addItem(b, 1, NOW); // lowered from 3 after ordering

            cart.takeOut(a, 2, LATER);
            cart.takeOut(b, 3, LATER);
            cart.takeOut(UUID.randomUUID(), 1, LATER); // removed by the customer meanwhile

            assertThat(cart.getLines()).isEmpty();
        }

        @Test
        void lines_areReadOnly() {
            Cart cart = Cart.forGuest(NOW);
            cart.addItem(a, 1, NOW);

            assertThatThrownBy(() -> cart.getLines().clear())
                    .isInstanceOf(UnsupportedOperationException.class);
        }
    }

    @Nested
    class Claiming {
        @Test
        void guestCart_getsAnOwner_keepsIdAndLines() {
            UUID customer = UUID.randomUUID();
            Cart cart = Cart.forGuest(NOW);
            cart.addItem(a, 2, NOW);
            UUID id = cart.getId();

            cart.claimBy(customer, LATER);

            assertThat(cart.getId()).isEqualTo(id);
            assertThat(cart.getCustomerId()).isEqualTo(customer);
            assertThat(cart.isGuest()).isFalse();
            assertThat(cart.getLines()).containsExactly(new CartLine(a, 2));
            assertThat(cart.getUpdatedAt()).isEqualTo(LATER);
        }

        @Test
        void ownedCart_cannotChangeHands() {
            UUID owner = UUID.randomUUID();
            Cart cart = Cart.forCustomer(owner, NOW);

            assertThatThrownBy(() -> cart.claimBy(UUID.randomUUID(), NOW))
                    .isInstanceOf(IllegalStateException.class);
            assertThat(cart.getCustomerId()).isEqualTo(owner);
        }

        @Test
        void ownerIsRequired() {
            Cart cart = Cart.forGuest(NOW);

            assertThatThrownBy(() -> cart.claimBy(null, NOW))
                    .isInstanceOf(IllegalArgumentException.class);
            assertThat(cart.isGuest()).isTrue();
        }
    }

    @Nested
    class Merging {
        @Test
        void guestLines_areAddedAndCappedAtFive() {
            Cart member = Cart.forCustomer(UUID.randomUUID(), NOW);
            member.addItem(a, 3, NOW);
            Cart guest = Cart.forGuest(NOW);
            guest.addItem(a, 4, NOW);
            guest.addItem(b, 2, NOW);

            List<UUID> capped = member.mergeFrom(guest, LATER);

            assertThat(member.getLines()).containsExactly(new CartLine(a, 5), new CartLine(b, 2));
            assertThat(capped).containsExactly(a);
            assertThat(member.getUpdatedAt()).isEqualTo(LATER);
            assertThat(guest.totalQuantity()).isEqualTo(6); // giỏ khách vãng lai giữ nguyên
        }

        @Test
        void mergingIntoItself_isRejected() {
            Cart cart = Cart.forGuest(NOW);

            assertThatThrownBy(() -> cart.mergeFrom(cart, NOW))
                    .isInstanceOf(IllegalArgumentException.class);
        }
    }

    @Test
    void cartLine_validation() {
        assertThatThrownBy(() -> new CartLine(UUID.randomUUID(), 6))
                .satisfies(e -> assertThat(codeOf(e)).isEqualTo("CART_LINE_LIMIT_EXCEEDED"));
        assertThatThrownBy(() -> new CartLine(UUID.randomUUID(), 0))
                .isInstanceOf(IllegalArgumentException.class);
    }

    /** Các biên tìm ra nhờ mutation testing (QA-01). */
    @Nested
    class Boundaries {
        @Test
        void isEmpty_isFalseOnceAnItemIsAdded() {
            Cart cart = Cart.forGuest(NOW);
            cart.addItem(a, 1, NOW);

            assertThat(cart.getLines()).isNotEmpty();
        }

        @Test
        void negativeQuantity_onExistingLine_isRejected() {
            Cart cart = Cart.forGuest(NOW);
            cart.addItem(a, 3, NOW);

            assertThatThrownBy(() -> cart.addItem(a, -1, NOW))
                    .isInstanceOf(IllegalArgumentException.class);
            assertThat(cart.quantityOf(a)).isEqualTo(3);
        }

        @Test
        void mergeReachingExactlyFive_isNotReportedAsCapped() {
            Cart member = Cart.forGuest(NOW);
            member.addItem(a, 2, NOW);
            Cart guest = Cart.forGuest(NOW);
            guest.addItem(a, 3, NOW);

            assertThat(member.mergeFrom(guest, NOW)).isEmpty();
            assertThat(member.quantityOf(a)).isEqualTo(5);
        }

        @Test
        void removeItem_touchesCart_onlyWhenSomethingWasRemoved() {
            Cart cart = Cart.forGuest(NOW);
            cart.addItem(a, 1, NOW);

            cart.removeItem(b, LATER);
            assertThat(cart.getUpdatedAt()).isEqualTo(NOW);

            cart.removeItem(a, LATER);
            assertThat(cart.getUpdatedAt()).isEqualTo(LATER);
        }
    }

    @Test
    void builder_rebuildsStoredCart() {
        UUID id = UUID.randomUUID();
        UUID customer = UUID.randomUUID();

        Cart cart =
                Cart.builder()
                        .id(id)
                        .customerId(customer)
                        .lines(List.of(new CartLine(b, 2), new CartLine(a, 1)))
                        .updatedAt(NOW)
                        .build();

        assertThat(cart.getId()).isEqualTo(id);
        assertThat(cart.getLines()).containsExactly(new CartLine(b, 2), new CartLine(a, 1));
        assertThat(cart.totalQuantity()).isEqualTo(3);
    }

    /** REV-07 B-7: the items of an order that ended unpaid come back, capped like a merge. */
    @Nested
    class PutBack {

        private final UUID sku = UUID.randomUUID();

        @Test
        void addsToWhatIsThere() {
            Cart cart = Cart.forGuest(NOW);
            cart.addItem(sku, 1, NOW);

            boolean capped = cart.putBack(sku, 2, NOW.plusSeconds(60));

            assertThat(capped).isFalse();
            assertThat(cart.quantityOf(sku)).isEqualTo(3);
            assertThat(cart.getUpdatedAt()).isEqualTo(NOW.plusSeconds(60));
        }

        @Test
        void startsALineForASkuNoLongerInTheCart() {
            Cart cart = Cart.forGuest(NOW);

            assertThat(cart.putBack(sku, 5, NOW)).isFalse();
            assertThat(cart.getLines()).containsExactly(new CartLine(sku, 5));
        }

        @Test
        void stopsAtTheLimitPerSize_andSaysSo() {
            Cart cart = Cart.forGuest(NOW);
            cart.addItem(sku, 4, NOW);

            assertThat(cart.putBack(sku, 2, NOW)).isTrue();
            assertThat(cart.quantityOf(sku)).isEqualTo(CartLine.MAX_QUANTITY);
        }

        @Test
        void exactlyAtTheLimit_isNotCapped() {
            Cart cart = Cart.forGuest(NOW);
            cart.addItem(sku, 3, NOW);

            assertThat(cart.putBack(sku, 2, NOW)).isFalse();
            assertThat(cart.quantityOf(sku)).isEqualTo(5);
        }

        @Test
        void nothingOrLess_isAProgrammingError() {
            Cart cart = Cart.forGuest(NOW);

            assertThatThrownBy(() -> cart.putBack(sku, 0, NOW))
                    .isInstanceOf(IllegalArgumentException.class);
            assertThat(cart.getLines()).isEmpty();
        }
    }

    /** REV-08: the cart tells the customer why it changed while they were not looking. */
    @Nested
    class RestoreNotice {

        private final UUID sku = UUID.randomUUID();
        private final UUID other = UUID.randomUUID();

        @Test
        void restore_remembersTheOrder_andWhetherALineWasCapped() {
            Cart cart = Cart.forGuest(NOW);
            cart.addItem(sku, 4, NOW);

            cart.restore("SS-2026-000001", Map.of(sku, 2, other, 1), NOW);

            assertThat(cart.getRestoredFrom()).isEqualTo("SS-2026-000001");
            assertThat(cart.isRestoredCapped()).isTrue();
            assertThat(cart.quantityOf(sku)).isEqualTo(CartLine.MAX_QUANTITY);
            assertThat(cart.quantityOf(other)).isOne();
        }

        @Test
        void restoreWithinTheLimit_isNotCapped() {
            Cart cart = Cart.forGuest(NOW);

            cart.restore("SS-2026-000001", Map.of(sku, 2), NOW);

            assertThat(cart.isRestoredCapped()).isFalse();
        }

        @Test
        void aLaterOrder_replacesTheNotice_withItsOwnCapping() {
            Cart cart = Cart.forGuest(NOW);
            cart.addItem(sku, 5, NOW);
            cart.restore("SS-2026-000001", Map.of(sku, 1), NOW);

            cart.restore("SS-2026-000002", Map.of(other, 1), NOW);

            assertThat(cart.getRestoredFrom()).isEqualTo("SS-2026-000002");
            assertThat(cart.isRestoredCapped()).isFalse();
        }

        @Test
        void theSameOrderAgain_keepsItsCapping() {
            Cart cart = Cart.forGuest(NOW);
            cart.addItem(sku, 5, NOW);
            cart.restore("SS-2026-000001", Map.of(sku, 1), NOW);

            cart.restore("SS-2026-000001", Map.of(other, 1), NOW);

            assertThat(cart.isRestoredCapped()).isTrue();
        }

        @Test
        void blankOrderNumber_isRefused() {
            Cart cart = Cart.forGuest(NOW);

            assertThatThrownBy(() -> cart.restore(" ", Map.of(sku, 1), NOW))
                    .isInstanceOf(IllegalArgumentException.class);
        }

        @Test
        void anyEditByTheCustomer_orBuying_endsTheNotice() {
            for (Consumer<Cart> edit :
                    List.<Consumer<Cart>>of(
                            c -> c.addItem(other, 1, NOW),
                            c -> c.changeQuantity(sku, 1, NOW),
                            c -> c.removeItem(sku, NOW),
                            c -> c.takeOut(sku, 1, NOW))) {
                Cart cart = Cart.forGuest(NOW);
                cart.addItem(sku, 5, NOW);
                cart.restore("SS-2026-000001", Map.of(sku, 1), NOW);

                edit.accept(cart);

                assertThat(cart.getRestoredFrom()).isNull();
                assertThat(cart.isRestoredCapped()).isFalse();
            }
        }

        @Test
        void removingASkuNotInTheCart_keepsTheNotice() {
            Cart cart = Cart.forGuest(NOW);
            cart.restore("SS-2026-000001", Map.of(sku, 1), NOW);

            cart.removeItem(other, NOW);

            assertThat(cart.getRestoredFrom()).isEqualTo("SS-2026-000001");
        }
    }
}
