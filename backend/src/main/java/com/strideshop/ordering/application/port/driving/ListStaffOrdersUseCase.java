package com.strideshop.ordering.application.port.driving;

import org.springframework.data.domain.Page;

import com.strideshop.ordering.application.dto.StaffOrderFilter;
import com.strideshop.ordering.application.dto.StaffOrderSummaryView;

/** Danh sách đơn cho staff, mới nhất trước (ORD-10). */
public interface ListStaffOrdersUseCase {

    /**
     * @param page đếm từ 0
     */
    Page<StaffOrderSummaryView> list(StaffOrderFilter filter, int page, int size);
}
