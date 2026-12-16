package com.strideshop.inventory.domain.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import com.strideshop.inventory.domain.exception.InvalidStockAdjustmentException;

class StockAdjustmentTest {

    private final UUID sku = UUID.randomUUID();

    @ParameterizedTest
    @CsvSource({"RECEIVE, 1", "ADJUST, 1", "ADJUST, -1"})
    void allowed(StockAdjustmentReason reason, int delta) {
        StockAdjustment adjustment = StockAdjustment.of(sku, reason, delta, "  December lot ");

        assertThat(adjustment.getSkuId()).isEqualTo(sku);
        assertThat(adjustment.getReason()).isEqualTo(reason);
        assertThat(adjustment.getDelta()).isEqualTo(delta);
        assertThat(adjustment.getNote()).isEqualTo("December lot");
    }

    @ParameterizedTest
    @CsvSource({"RECEIVE, 0", "ADJUST, 0", "RECEIVE, -1"})
    void refused(StockAdjustmentReason reason, int delta) {
        assertThatThrownBy(() -> StockAdjustment.of(sku, reason, delta, "note"))
                .isInstanceOf(InvalidStockAdjustmentException.class)
                .hasFieldOrPropertyWithValue("code", "INVALID_STOCK_ADJUSTMENT");
    }

    @Test
    void needsANote() {
        assertThatThrownBy(() -> StockAdjustment.of(sku, StockAdjustmentReason.ADJUST, 1, " "))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
