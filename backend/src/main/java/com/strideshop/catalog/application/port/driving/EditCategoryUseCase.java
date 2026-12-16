package com.strideshop.catalog.application.port.driving;

import com.strideshop.catalog.application.dto.AdminCategoryView;
import com.strideshop.catalog.application.dto.EditCategoryCommand;

/** Đổi tên, thứ tự, ẩn/hiện danh mục. Slug và path không đổi. */
public interface EditCategoryUseCase {

    AdminCategoryView execute(EditCategoryCommand command);
}
