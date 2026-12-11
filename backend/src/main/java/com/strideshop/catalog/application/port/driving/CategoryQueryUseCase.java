package com.strideshop.catalog.application.port.driving;

import java.util.List;

import com.strideshop.catalog.application.dto.CategoryNodeView;

public interface CategoryQueryUseCase {

    /** Toàn bộ cây danh mục (FR-CAT-01): danh sách nút gốc, mỗi nút chứa con của nó. */
    List<CategoryNodeView> getTree();
}
