package com.strideshop.catalog.application.port.driving;

import com.strideshop.catalog.application.dto.AddSkuCommand;
import com.strideshop.catalog.application.dto.AdminProductView;

/** Thêm một size vào colorway, kèm dòng tồn kho 0 trong cùng transaction. */
public interface AddSkuUseCase {

    AdminProductView execute(AddSkuCommand command);
}
