package com.strideshop.catalog.application.port.driven;

import java.util.Optional;
import java.util.UUID;

import com.strideshop.catalog.domain.model.Product;

/** Lưu và đọc aggregate {@link Product} cùng toàn bộ colorway, ảnh, badge, SKU. */
public interface ProductRepositoryPort {

    /** Thêm mới hoặc cập nhật; chỉ những dòng thật sự đổi mới bị ghi xuống DB. */
    Product save(Product product);

    Optional<Product> findById(UUID id);

    Optional<Product> findBySlug(String slug);

    /** Sản phẩm chứa colorway có mã này (trang PDP đi theo mã colorway). */
    Optional<Product> findByColorwayCode(String colorwayCode);
}
