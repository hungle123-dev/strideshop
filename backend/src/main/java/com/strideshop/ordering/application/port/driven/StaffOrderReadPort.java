package com.strideshop.ordering.application.port.driven;

import java.util.List;

import com.strideshop.ordering.application.dto.StaffOrderFilter;
import com.strideshop.ordering.application.dto.StaffOrderSummaryView;

/** Đọc danh sách đơn cho staff, không dựng lại aggregate. */
public interface StaffOrderReadPort {

    /** Mới nhất trước. */
    List<StaffOrderSummaryView> findPage(StaffOrderFilter filter, long offset, int limit);

    long count(StaffOrderFilter filter);
}
