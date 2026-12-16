package com.strideshop.catalog.application.port.driven;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.strideshop.catalog.application.dto.AdminProductFilter;
import com.strideshop.catalog.application.dto.AdminProductSummaryView;
import com.strideshop.catalog.application.dto.ProductLastEdit;

/** Đọc danh sách sản phẩm cho admin, không dựng lại aggregate. */
public interface AdminProductReadPort {

    /** Sửa gần đây nhất trước. */
    List<AdminProductSummaryView> findPage(AdminProductFilter filter, long offset, int limit);

    long count(AdminProductFilter filter);

    /** Rỗng khi không có sản phẩm này. */
    Optional<ProductLastEdit> findLastEdit(UUID productId);

    /** Mọi SKU của sản phẩm, kể cả đang ẩn. */
    List<UUID> findSkuIds(UUID productId);
}
