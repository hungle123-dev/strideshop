package com.strideshop.catalog.application.port.driving;

import com.strideshop.catalog.application.dto.AdminProductView;
import com.strideshop.catalog.application.dto.CreateProductCommand;

/** Tạo sản phẩm ở trạng thái DRAFT, chưa có colorway; tên ra slug trùng thì 409. */
public interface CreateProductUseCase {

    AdminProductView execute(CreateProductCommand command);
}
