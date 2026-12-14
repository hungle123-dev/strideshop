package com.strideshop.ordering.application.port.driving;

import com.strideshop.ordering.application.dto.OrderDetailView;
import com.strideshop.ordering.application.dto.OrderViewer;

/** Xem một đơn: khách vãng lai vừa đặt (M3 plan D-10) hoặc tài khoản đã đặt (ORD-08). */
public interface GetOrderUseCase {

    /**
     * @param orderNumber mã đơn trên URL, chưa kiểm định dạng
     * @throws com.strideshop.ordering.domain.exception.OrderNotFoundException không có đơn, hoặc
     *     người gọi không được xem đơn này
     */
    OrderDetailView get(String orderNumber, OrderViewer viewer);
}
