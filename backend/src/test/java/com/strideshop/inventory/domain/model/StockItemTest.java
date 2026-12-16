package com.strideshop.inventory.domain.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.UUID;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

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
        void level_atThreshold_isLow() {
            assertThat(StockItem.of(id, 5).level(5)).isEqualTo(StockLevel.LOW);
            assertThat(StockItem.of(id, 6).level(5)).isEqualTo(StockLevel.IN_STOCK);
        }
    }
}
