package com.strideshop.catalog.application.port.driving;

import java.util.List;

import com.strideshop.catalog.application.dto.AdminCategoryView;

/** Mọi danh mục cho admin, kể cả đang ẩn; cha đứng trước con. */
public interface AdminCategoryQueryUseCase {

    List<AdminCategoryView> list();
}
