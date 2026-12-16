package com.strideshop.inventory.application.port.driving;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

import com.strideshop.inventory.application.dto.StockView;

/**
 * Số tồn chính xác, chỉ cho màn hình của admin (WEB-15). Khách chỉ thấy còn hay hết, qua {@link
 * GetAvailabilityUseCase}.
 */
public interface GetStockUseCase {

    /** SKU chưa có dòng tồn kho thì không có trong kết quả. */
    List<StockView> of(Collection<UUID> skuIds);
}
