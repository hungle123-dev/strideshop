package com.strideshop.catalog.application.port.driven;

import java.util.List;

import com.strideshop.catalog.application.dto.AdminProductFilter;
import com.strideshop.catalog.application.dto.AdminProductSummaryView;

/** Đọc danh sách sản phẩm cho admin, không dựng lại aggregate. */
public interface AdminProductReadPort {

    /** Sửa gần đây nhất trước. */
    List<AdminProductSummaryView> findPage(AdminProductFilter filter, long offset, int limit);

    long count(AdminProductFilter filter);
}
