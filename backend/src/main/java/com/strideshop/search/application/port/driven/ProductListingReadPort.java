package com.strideshop.search.application.port.driven;

import java.time.Instant;
import java.util.List;

import com.strideshop.search.application.dto.ProductCardView;
import com.strideshop.search.application.dto.ProductSearchCriteria;

/**
 * Read model của PLP: đọc thẳng bảng của catalog và inventory bằng SQL, không ghi (ADR-0008). M6
 * thay cài đặt bằng OpenSearch mà không đổi port.
 */
public interface ProductListingReadPort {

    /**
     * @param newSince sản phẩm phát hành sau mốc này có badge {@code NEW}
     */
    List<ProductCardView> findPage(ProductSearchCriteria criteria, Instant newSince);

    long count(ProductSearchCriteria criteria);
}
