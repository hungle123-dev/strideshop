package com.strideshop.catalog.application.port.driving;

import java.util.UUID;

import org.springframework.data.domain.Page;

import com.strideshop.catalog.application.dto.AdminProductFilter;
import com.strideshop.catalog.application.dto.AdminProductSummaryView;
import com.strideshop.catalog.application.dto.AdminProductView;

/** Đọc sản phẩm ở mọi trạng thái cho màn hình admin. */
public interface AdminProductQueryUseCase {

    /** Sửa gần đây nhất trước; {@code page} đếm từ 0. */
    Page<AdminProductSummaryView> list(AdminProductFilter filter, int page, int size);

    AdminProductView get(UUID productId);
}
