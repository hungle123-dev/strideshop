package com.strideshop.devseed.application.port.driven;

import java.util.List;

import com.strideshop.catalog.domain.model.Category;
import com.strideshop.devseed.application.dto.SeedProduct;

/** Ghi dữ liệu seed thẳng vào bảng của catalog và inventory. */
public interface SeedDatabasePort {

    int countProducts();

    void insertCategories(List<Category> categories);

    /** Sản phẩm, colorway (+ ảnh, badge), SKU và {@code inventory.stock_item}. */
    void insertProducts(List<SeedProduct> products);
}
