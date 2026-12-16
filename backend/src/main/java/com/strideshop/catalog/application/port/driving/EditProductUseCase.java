package com.strideshop.catalog.application.port.driving;

import com.strideshop.catalog.application.dto.AdminProductView;
import com.strideshop.catalog.application.dto.EditProductCommand;

/** Thay thông tin chung của sản phẩm. Slug không đổi. */
public interface EditProductUseCase {

    AdminProductView execute(EditProductCommand command);
}
