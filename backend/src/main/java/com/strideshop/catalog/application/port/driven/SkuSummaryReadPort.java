package com.strideshop.catalog.application.port.driven;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

import com.strideshop.catalog.application.dto.SkuSummaryView;

public interface SkuSummaryReadPort {

    /** SKU đã publish trong {@code skuIds}, không theo thứ tự nào. */
    List<SkuSummaryView> findPublished(Collection<UUID> skuIds);
}
