package com.strideshop.catalog.application.port.driving;

import com.strideshop.catalog.application.dto.AdminProductView;
import com.strideshop.catalog.application.dto.EditSkuCommand;

/** Ẩn hoặc hiện một SKU. */
public interface EditSkuUseCase {

    AdminProductView execute(EditSkuCommand command);
}
