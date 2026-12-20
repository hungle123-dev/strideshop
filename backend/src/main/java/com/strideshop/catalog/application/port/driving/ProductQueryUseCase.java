package com.strideshop.catalog.application.port.driving;

import java.util.List;

import com.strideshop.catalog.application.dto.ProductDetailView;

public interface ProductQueryUseCase {

    /** WISH-01: khi gộp, giữ cả mã thuộc sản phẩm từng phát hành rồi ngừng bán. */
    List<String> releasedCodes(List<String> codes);

    /**
     * PDP theo mã colorway, chỉ sản phẩm đã publish.
     *
     * @throws com.strideshop.catalog.domain.exception.ProductNotFoundException khi mã không tồn tại
     *     hoặc sản phẩm chưa publish / đã lưu trữ
     */
    ProductDetailView getByColorwayCode(String colorwayCode);
}
