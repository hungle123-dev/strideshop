package com.strideshop.catalog.application.port.driving;

import java.util.Collection;
import java.util.Map;
import java.util.UUID;

import com.strideshop.catalog.application.dto.SkuSummaryView;

/**
 * Module khác (cart) hỏi thông tin hiển thị của SKU theo id (D-6), không cần biết {@code
 * catalog.domain}.
 */
public interface SkuSummaryQueryUseCase {

    /**
     * Chỉ trả SKU thuộc sản phẩm đã publish; id không có hoặc sản phẩm chưa publish thì vắng mặt
     * trong kết quả.
     */
    Map<UUID, SkuSummaryView> findPublished(Collection<UUID> skuIds);
}
