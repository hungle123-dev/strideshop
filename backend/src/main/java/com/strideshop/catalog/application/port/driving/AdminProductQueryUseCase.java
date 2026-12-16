package com.strideshop.catalog.application.port.driving;

import java.util.List;
import java.util.UUID;

import org.springframework.data.domain.Page;

import com.strideshop.catalog.application.dto.AdminProductFilter;
import com.strideshop.catalog.application.dto.AdminProductSummaryView;
import com.strideshop.catalog.application.dto.AdminProductView;
import com.strideshop.catalog.application.dto.ProductLastEditView;
import com.strideshop.inventory.application.dto.StockView;

/** Đọc sản phẩm ở mọi trạng thái cho màn hình admin. */
public interface AdminProductQueryUseCase {

    /** Sửa gần đây nhất trước; {@code page} đếm từ 0. */
    Page<AdminProductSummaryView> list(AdminProductFilter filter, int page, int size);

    AdminProductView get(UUID productId);

    /** Ai sửa gần nhất (WEB-15): để nói cho admin vừa bị từ chối vì sửa sau người khác. */
    ProductLastEditView lastEdit(UUID productId);

    /** Tồn kho từng SKU của sản phẩm, kể cả SKU đang ẩn (WEB-15). */
    List<StockView> stock(UUID productId);
}
