package com.strideshop.catalog.application.port.driving;

import com.strideshop.catalog.application.dto.ProductDetailView;

public interface ProductQueryUseCase {

    /**
     * PDP theo mã colorway, chỉ sản phẩm đã publish.
     *
     * @throws com.strideshop.catalog.domain.exception.ProductNotFoundException khi mã không tồn tại
     *     hoặc sản phẩm chưa publish / đã lưu trữ
     */
    ProductDetailView getByColorwayCode(String colorwayCode);
}
