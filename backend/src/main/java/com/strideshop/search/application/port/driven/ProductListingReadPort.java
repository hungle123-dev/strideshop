package com.strideshop.search.application.port.driven;

import java.time.Instant;
import java.util.List;

import com.strideshop.search.application.dto.ProductCardView;
import com.strideshop.search.application.dto.ProductSearchCriteria;
import com.strideshop.search.application.dto.SearchTerms;

/**
 * Read model của PLP: đọc thẳng bảng của catalog và inventory bằng SQL, không ghi (ADR-0008). Tìm
 * theo chữ thì hỏi thêm chỉ mục của search: phối màu nào khớp chữ (ADR-0017).
 */
public interface ProductListingReadPort {

    List<ProductCardView> findByCodes(List<String> codes, Instant newSince);

    /**
     * @param terms chữ đã đối chiếu từ điển; {@link SearchTerms#ANY} khi không tìm theo chữ
     * @param newSince sản phẩm phát hành sau mốc này có badge {@code NEW}
     */
    List<ProductCardView> findPage(
            ProductSearchCriteria criteria, SearchTerms terms, Instant newSince);

    long count(ProductSearchCriteria criteria, SearchTerms terms);
}
