package com.strideshop.inventory.domain.model;

import java.util.UUID;

import com.strideshop.common.domain.util.Preconditions;
import com.strideshop.inventory.domain.exception.InvalidStockAdjustmentException;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * Một lần admin nhập hàng hoặc chỉnh kho (ADM-03): <b>thay đổi bao nhiêu</b>, không phải "đặt thành
 * bao nhiêu". Trong lúc admin đếm hàng vẫn có người mua, nên ghi đè số đếm được sẽ xóa mất những
 * lần bán đó.
 *
 * <p>Kho còn đủ để giảm hay không thì chỉ DB trả lời đúng được, ở {@code
 * StockAdjustmentJdbcAdapter}.
 */
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class StockAdjustment {

    private UUID skuId;
    private StockAdjustmentReason reason;

    /** Dương là thêm, âm là bớt. */
    private int delta;

    private String note;

    public static StockAdjustment of(
            UUID skuId, StockAdjustmentReason reason, int delta, String note) {
        Preconditions.requireNonNull(skuId, "skuId");
        Preconditions.requireNonNull(reason, "reason");
        Preconditions.requireNotBlank(note, "note");
        if (delta == 0) {
            throw new InvalidStockAdjustmentException("The adjustment must not be zero");
        }
        if (reason == StockAdjustmentReason.RECEIVE && delta < 0) {
            throw new InvalidStockAdjustmentException(
                    "Receiving goods cannot take stock away; use ADJUST");
        }
        StockAdjustment adjustment = new StockAdjustment();
        adjustment.skuId = skuId;
        adjustment.reason = reason;
        adjustment.delta = delta;
        adjustment.note = note.strip();
        return adjustment;
    }
}
