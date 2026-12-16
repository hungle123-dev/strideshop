package com.strideshop.inventory.application.port.driven;

import java.util.Optional;
import java.util.UUID;

import com.strideshop.inventory.domain.model.StockAdjustment;
import com.strideshop.inventory.domain.model.StockItem;

public interface StockAdjustmentPort {

    /**
     * Cộng {@code delta} vào {@code on_hand} và ghi một dòng sổ {@code inventory_movement}, chỉ khi
     * sau đó kho vẫn đủ cho số đang giữ. Gọi trong transaction.
     *
     * @return tồn kho sau khi chỉnh; rỗng khi không đủ hàng để bớt, hoặc không có SKU này
     */
    Optional<StockItem> adjust(StockAdjustment adjustment, UUID adminId);
}
