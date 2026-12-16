package com.strideshop.inventory.infrastructure.restapi.uidto;

import java.util.UUID;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import com.strideshop.inventory.application.dto.AdjustStockCommand;
import com.strideshop.inventory.domain.model.StockAdjustmentReason;

/**
 * {@code POST /admin/skus/{id}/stock-adjustments}.
 *
 * @param reason RECEIVE: hàng về, chỉ tăng; ADJUST: sửa cho khớp thực tế, tăng hoặc giảm
 * @param delta thêm (dương) hoặc bớt (âm) bao nhiêu, không phải số tồn mới; tối đa 100.000 một lần
 * @param note lý do, lưu vào sổ kho
 */
public record AdjustStockRequest(
        @NotNull StockAdjustmentReason reason,
        @NotNull @Min(-100_000) @Max(100_000) Integer delta,
        @NotBlank @Size(max = 500) String note) {

    public AdjustStockCommand toCommand(UUID adminId, UUID skuId) {
        return new AdjustStockCommand(adminId, skuId, reason, delta, note);
    }
}
