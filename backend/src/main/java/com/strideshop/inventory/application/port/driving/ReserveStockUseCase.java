package com.strideshop.inventory.application.port.driving;

import com.strideshop.inventory.application.dto.ReserveStockCommand;

public interface ReserveStockUseCase {

    /**
     * Giữ hàng cho mọi dòng hoặc không dòng nào (FR-CHK-03).
     *
     * @throws com.strideshop.inventory.domain.exception.StockShortageException khi có dòng thiếu
     *     hàng, liệt kê đủ mọi dòng thiếu
     */
    void reserve(ReserveStockCommand command);
}
