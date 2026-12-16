package com.strideshop.catalog.application.port.driving;

import com.strideshop.catalog.application.dto.AdminCategoryView;
import com.strideshop.catalog.application.dto.CreateCategoryCommand;

/** Tạo danh mục gốc hoặc danh mục con; slug trùng thì 409. */
public interface CreateCategoryUseCase {

    AdminCategoryView execute(CreateCategoryCommand command);
}
