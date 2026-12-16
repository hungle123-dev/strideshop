package com.strideshop.catalog.application.port.driving;

import com.strideshop.catalog.application.dto.AddColorwayCommand;
import com.strideshop.catalog.application.dto.AdminProductView;

/** Thêm colorway vào sản phẩm; mã trùng thì 409. Sản phẩm đang bán thì colorway mới bị ẩn. */
public interface AddColorwayUseCase {

    AdminProductView execute(AddColorwayCommand command);
}
