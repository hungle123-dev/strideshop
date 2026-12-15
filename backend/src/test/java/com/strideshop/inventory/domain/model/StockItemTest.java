package com.strideshop.inventory.domain.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.UUID;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import com.strideshop.inventory.domain.exception.InsufficientStockException;

/** Core invariant (NFR-CONS-01): 0 <= reserved <= onHand, i.e. available >= 0. */
class StockItemTest {

    private final UUID sku = UUID.randomUUID();

    private void assertState(StockItem s, int onHand, int reserved) {
        assertThat(s.getOnHand()).as("onHand").isEqualTo(onHand);
        assertThat(s.getReserved()).as("reserved").isEqualTo(reserved);
        assertThat(s.available()).as("available").isEqualTo(onHand - reserved);
    }

    @Nested
    class Creation {
        @Test
        void newItem_hasNothingReserved() {
            StockItem s = StockItem.of(sku, 5);

            assertState(s, 5, 0);
            assertThat(s.getSkuId()).isEqualTo(sku);
        }

        @Test
        void builder_rebuildsStoredItem() {
            StockItem s = StockItem.builder().skuId(sku).onHand(5).reserved(2).build();

            assertState(s, 5, 2);
            assertThat(s.getId()).isEqualTo(sku);
        }

        @Test
        void negativeOnHand_isRejected() {
            assertThatThrownBy(() -> StockItem.of(sku, -1))
                    .isInstanceOf(IllegalArgumentException.class);
        }
    }

    @Nested
    class RestockAndAdjust {
        @Test
        void restock_increasesOnHand() {
            StockItem s = StockItem.of(sku, 0);

            s.restock(4);

            assertState(s, 4, 0);
        }

        @Test
        void adjust_canIncreaseOrDecrease() {
            StockItem s = StockItem.of(sku, 10);

            s.adjust(-3);
            assertState(s, 7, 0);

            s.adjust(+5);
            assertState(s, 12, 0);
        }

        @Test
        void adjust_cannotGoBelowReserved() {
            StockItem s = StockItem.builder().skuId(sku).onHand(5).reserved(4).build();

            assertThatThrownBy(() -> s.adjust(-2)).isInstanceOf(InsufficientStockException.class);
            assertState(s, 5, 4);
        }

        @Test
        void adjust_byZero_isRejected() {
            assertThatThrownBy(() -> StockItem.of(sku, 5).adjust(0))
                    .isInstanceOf(IllegalArgumentException.class);
        }
    }

    @ParameterizedTest
    @ValueSource(ints = {0, -1})
    void restock_mustBePositive(int qty) {
        StockItem s = StockItem.of(sku, 5);

        assertThatThrownBy(() -> s.restock(qty)).isInstanceOf(IllegalArgumentException.class);
        assertState(s, 5, 0);
    }

    // Public API exposes only a level, never the exact count (docs/06 §4.1)
    @ParameterizedTest
    @CsvSource({
        "0, 0, OUT",
        "5, 5, OUT",
        "3, 0, LOW",
        "5, 2, LOW",
        "6, 0, IN_STOCK",
        "20, 3, IN_STOCK"
    })
    void level(int onHand, int reserved, StockLevel expected) {
        StockItem s = StockItem.builder().skuId(sku).onHand(onHand).reserved(reserved).build();

        assertThat(s.level(5)).isEqualTo(expected);
    }

    // Cart warning (FR-CART-05): enough for the quantity in the cart, fewer, or none at all
    @ParameterizedTest
    @CsvSource({
        "0, 0, 1, OUT",
        "4, 4, 1, OUT",
        "5, 3, 3, SHORT",
        "2, 0, 3, SHORT",
        "5, 2, 3, IN_STOCK",
        "3, 0, 3, IN_STOCK",
        "20, 0, 5, IN_STOCK"
    })
    void coverage(int onHand, int reserved, int quantity, StockCoverage expected) {
        StockItem s = StockItem.builder().skuId(sku).onHand(onHand).reserved(reserved).build();

        assertThat(s.coverage(quantity)).isEqualTo(expected);
    }

    @ParameterizedTest
    @ValueSource(ints = {0, -1})
    void coverage_ofNothing_isRejected(int quantity) {
        StockItem s = StockItem.of(sku, 3);

        assertThatThrownBy(() -> s.coverage(quantity)).isInstanceOf(IllegalArgumentException.class);
    }

    /** Các biên tìm ra nhờ mutation testing (QA-01). */
    @Nested
    class Boundaries {
        private final UUID id = UUID.randomUUID();

        @Test
        void adjust_downToExactlyAvailable_isAllowed_oneMoreIsNot() {
            StockItem s = StockItem.builder().skuId(id).onHand(10).reserved(4).build();

            s.adjust(-6);

            assertThat(s.getOnHand()).isEqualTo(4);
            assertThat(s.available()).isZero();
            assertThatThrownBy(() -> s.adjust(-1))
                    .isInstanceOfSatisfying(
                            InsufficientStockException.class,
                            e -> {
                                assertThat(e.getCode()).isEqualTo("INSUFFICIENT_STOCK");
                                assertThat(e.getSkuId()).isEqualTo(id);
                                assertThat(e.getRequested()).isEqualTo(1);
                                assertThat(e.getAvailable()).isZero();
                            });
            assertThat(s.getOnHand()).isEqualTo(4);
        }

        @Test
        void level_atThreshold_isLow() {
            assertThat(StockItem.of(id, 5).level(5)).isEqualTo(StockLevel.LOW);
            assertThat(StockItem.of(id, 6).level(5)).isEqualTo(StockLevel.IN_STOCK);
        }
    }
}
