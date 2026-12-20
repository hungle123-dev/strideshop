package com.strideshop.search.application.port.driven;

import com.strideshop.search.application.dto.FacetCountsView;
import com.strideshop.search.application.dto.ProductSearchCriteria;
import com.strideshop.search.application.dto.SearchTerms;

public interface FacetCountsReadPort {

    /** Số đếm theo D-9 cho bộ lọc này; trang và cách sắp không ảnh hưởng. */
    FacetCountsView count(ProductSearchCriteria criteria, SearchTerms terms);
}
