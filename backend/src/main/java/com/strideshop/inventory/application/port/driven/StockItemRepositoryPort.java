package com.strideshop.inventory.application.port.driven;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.strideshop.inventory.domain.model.StockItem;

public interface StockItemRepositoryPort {

    /** Thêm mới hoặc ghi đè; bị đổi đồng thời ở chỗ khác thì báo lỗi optimistic lock. */
    StockItem save(StockItem stockItem);

    Optional<StockItem> findBySkuId(UUID skuId);

    List<StockItem> findBySkuIds(Collection<UUID> skuIds);
}
