package com.strideshop.search.application.port.driving;

import com.strideshop.search.application.dto.FacetCountsView;
import com.strideshop.search.application.dto.ProductSearchCriteria;

public interface FacetCountsUseCase {

    /** Số đếm cho bộ lọc của PLP (FR-SRCH-06, D-9). */
    FacetCountsView facets(ProductSearchCriteria criteria);
}
