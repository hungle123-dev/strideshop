package com.strideshop.catalog.application.port.driving;

import com.strideshop.catalog.application.dto.AdminProductView;
import com.strideshop.catalog.application.dto.EditColorwayCommand;

/** Sửa màu, giá, badge, ẩn/hiện một colorway. Mã không đổi. */
public interface EditColorwayUseCase {

    AdminProductView execute(EditColorwayCommand command);
}
