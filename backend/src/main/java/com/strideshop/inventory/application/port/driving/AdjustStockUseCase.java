package com.strideshop.inventory.application.port.driving;

import com.strideshop.inventory.application.dto.AdjustStockCommand;
import com.strideshop.inventory.application.dto.StockView;

public interface AdjustStockUseCase {

    /** Trả về tồn kho ngay sau lần chỉnh này. */
    StockView execute(AdjustStockCommand command);
}
