package com.strideshop.ordering.application.port.driving;

import com.strideshop.ordering.application.dto.OrderDetailView;

/** Guest xem lại đơn vừa đặt bằng token trong cookie {@code order_access} (M3 plan D-10). */
public interface GetGuestOrderUseCase {

    /**
     * @param orderNumber mã đơn trên URL, chưa kiểm định dạng
     * @param accessToken giá trị cookie; {@code null} khi không có
     * @throws com.strideshop.ordering.domain.exception.OrderNotFoundException không có đơn, sai
     *     token hoặc quá hạn xem
     */
    OrderDetailView get(String orderNumber, String accessToken);
}
