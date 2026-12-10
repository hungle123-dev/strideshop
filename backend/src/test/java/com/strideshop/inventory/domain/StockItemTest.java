package com.strideshop.inventory.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.strideshop.shared.domain.SkuId;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

/** Core invariant (NFR-CONS-01): 0 <= reserved <= onHand, i.e. available >= 0. */
class StockItemTest {

  private final SkuId sku = SkuId.newId();

  private void assertState(StockItem s, int onHand, int reserved) {
    assertThat(s.onHand()).as("onHand").isEqualTo(onHand);
    assertThat(s.reserved()).as("reserved").isEqualTo(reserved);
    assertThat(s.available()).as("available").isEqualTo(onHand - reserved);
  }

  @Nested
  class Creation {
    @Test
    void newItem_hasNothingReserved() {
      StockItem s = StockItem.of(sku, 5);

      assertState(s, 5, 0);
      assertThat(s.skuId()).isEqualTo(sku);
    }

    @Test
    void restore_fromStorage() {
      assertState(StockItem.restore(sku, 5, 2), 5, 2);
    }

    @ParameterizedTest
    @CsvSource({"5, 6", "5, -1", "-1, 0"})
    void restore_withBrokenInvariant_isRejected(int onHand, int reserved) {
      assertThatThrownBy(() -> StockItem.restore(sku, onHand, reserved))
          .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void negativeOnHand_isRejected() {
      assertThatThrownBy(() -> StockItem.of(sku, -1)).isInstanceOf(IllegalArgumentException.class);
    }
  }

  @Nested
  class Reserve {
    @Test
    void reserve_reducesAvailable() {
      StockItem s = StockItem.of(sku, 5);

      s.reserve(2);

      assertState(s, 5, 2);
    }

    @Test
    void reserve_exactlyAvailable_isAllowed() {
      StockItem s = StockItem.of(sku, 1);

      s.reserve(1);

      assertState(s, 1, 1);
    }

    @Test
    void reserve_moreThanAvailable_throwsAndChangesNothing() {
      StockItem s = StockItem.of(sku, 3);
      s.reserve(2);

      assertThatThrownBy(() -> s.reserve(2))
          .isInstanceOfSatisfying(
              InsufficientStockException.class,
              e -> {
                assertThat(e.code()).isEqualTo("INSUFFICIENT_STOCK");
                assertThat(e.skuId()).isEqualTo(sku);
                assertThat(e.requested()).isEqualTo(2);
                assertThat(e.available()).isEqualTo(1);
              });
      assertState(s, 3, 2);
    }
  }

  @Nested
  class Release {
    @Test
    void release_returnsReservedToAvailable() {
      StockItem s = StockItem.of(sku, 5);
      s.reserve(3);

      s.release(2);

      assertState(s, 5, 1);
    }

    @Test
    void release_moreThanReserved_isRejected() {
      StockItem s = StockItem.of(sku, 5);
      s.reserve(1);

      assertThatThrownBy(() -> s.release(2)).isInstanceOf(IllegalStateException.class);
      assertState(s, 5, 1);
    }
  }

  @Nested
  class Commit {
    @Test
    void commit_removesFromOnHandAndReserved() {
      StockItem s = StockItem.of(sku, 5);
      s.reserve(2);

      s.commit(2);

      assertState(s, 3, 0);
    }

    @Test
    void commit_withoutReservation_isRejected() {
      StockItem s = StockItem.of(sku, 5);

      assertThatThrownBy(() -> s.commit(1)).isInstanceOf(IllegalStateException.class);
      assertState(s, 5, 0);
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
      StockItem s = StockItem.of(sku, 5);
      s.reserve(4);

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
  void quantities_mustBePositive(int qty) {
    StockItem s = StockItem.of(sku, 5);

    assertThatThrownBy(() -> s.reserve(qty)).isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> s.release(qty)).isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> s.commit(qty)).isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> s.restock(qty)).isInstanceOf(IllegalArgumentException.class);
  }

  @Test
  void fullLifecycle_reserveCommitRestock() {
    StockItem s = StockItem.of(sku, 2);

    s.reserve(1); // khách A bắt đầu thanh toán
    s.reserve(1); // khách B bắt đầu thanh toán
    assertThat(s.available()).isZero();
    s.release(1); // B hết hạn 15'
    s.commit(1); // A thanh toán thành công
    s.restock(1); // A hủy đơn đã trả tiền

    assertState(s, 2, 0);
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
    StockItem s = StockItem.of(sku, onHand);
    if (reserved > 0) {
      s.reserve(reserved);
    }

    assertThat(s.level(5)).isEqualTo(expected);
  }

  /** Edge cases found by mutation testing (QA-01). */
  @Nested
  class Boundaries {
    private final com.strideshop.shared.domain.SkuId id =
        com.strideshop.shared.domain.SkuId.newId();

    @Test
    void adjust_downToExactlyAvailable_isAllowed_oneMoreIsNot() {
      StockItem s = StockItem.restore(id, 10, 4);

      s.adjust(-6);

      assertThat(s.onHand()).isEqualTo(4);
      assertThat(s.available()).isZero();
      assertThatThrownBy(() -> s.adjust(-1))
          .isInstanceOfSatisfying(
              InsufficientStockException.class,
              e -> {
                assertThat(e.requested()).isEqualTo(1);
                assertThat(e.available()).isZero();
              });
      assertThat(s.onHand()).isEqualTo(4);
    }

    @Test
    void level_atThreshold_isLow() {
      assertThat(StockItem.of(id, 5).level(5)).isEqualTo(StockLevel.LOW);
      assertThat(StockItem.of(id, 6).level(5)).isEqualTo(StockLevel.IN_STOCK);
    }
  }
}
