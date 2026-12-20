package com.strideshop.catalog.application.port.driven;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.strideshop.catalog.domain.model.Product;

/** Lưu và đọc aggregate {@link Product} cùng toàn bộ colorway, ảnh, badge, SKU. */
public interface ProductRepositoryPort {

    List<String> releasedCodes(List<String> codes);

    /** Thêm mới hoặc cập nhật; chỉ những dòng thật sự đổi mới bị ghi xuống DB. */
    Product save(Product product);

    Optional<Product> findById(UUID id);

    /**
     * Giành quyền sửa sản phẩm tới hết transaction rồi đọc nó (ADM-01). Đã có người lưu sau {@code
     * version} thì ném {@code OptimisticLockingFailureException} (409 {@code
     * CONCURRENT_MODIFICATION}). Tính cả khi người kia chỉ sửa một colorway hay SKU.
     *
     * @param editorId admin đang sửa, lưu lại để báo cho người bị từ chối biết ai sửa trước
     * @return rỗng khi không có sản phẩm này
     */
    Optional<Product> claimForEdit(UUID id, long version, UUID editorId);

    Optional<UUID> findIdByColorwayId(UUID colorwayId);

    Optional<UUID> findIdBySkuId(UUID skuId);

    Optional<Product> findBySlug(String slug);

    /** Sản phẩm chứa colorway có mã này (trang PDP đi theo mã colorway). */
    Optional<Product> findByColorwayCode(String colorwayCode);
}
