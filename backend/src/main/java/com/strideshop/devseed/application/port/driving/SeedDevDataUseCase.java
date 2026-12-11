package com.strideshop.devseed.application.port.driving;

import com.strideshop.devseed.application.dto.SeedReport;

public interface SeedDevDataUseCase {

    /**
     * Sinh {@code productCount} sản phẩm giả kèm danh mục và tồn kho; cùng {@code randomSeed} thì
     * cùng dữ liệu. Catalog đã có sản phẩm thì bỏ qua.
     */
    SeedReport seed(int productCount, long randomSeed);
}
