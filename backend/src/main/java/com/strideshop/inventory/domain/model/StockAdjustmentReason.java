package com.strideshop.inventory.domain.model;

/** Vì sao admin đổi tồn kho; trùng mã {@code reason} trong sổ {@code inventory_movement}. */
public enum StockAdjustmentReason {
    /** Hàng mới về kho: chỉ tăng. */
    RECEIVE,
    /** Sửa cho khớp thực tế: kiểm kê lệch, hàng hỏng, mất. Tăng hoặc giảm. */
    ADJUST
}
