package com.strideshop.ordering.application.port.driving;

import com.strideshop.ordering.application.dto.StaffOrderDetailView;

/** Staff mở một đơn bất kỳ để xử lý (WEB-16). Ai là staff thì {@code SecurityConfig} kiểm. */
public interface GetStaffOrderUseCase {

    /**
     * @param orderNumber mã đơn trên URL, chưa kiểm định dạng
     * @throws com.strideshop.ordering.domain.exception.OrderNotFoundException không có đơn
     */
    StaffOrderDetailView get(String orderNumber);
}
