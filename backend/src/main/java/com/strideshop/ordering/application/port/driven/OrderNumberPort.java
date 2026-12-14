package com.strideshop.ordering.application.port.driven;

import com.strideshop.ordering.domain.model.OrderNumber;

/** Cấp mã đơn mới, không trùng kể cả khi nhiều checkout chạy cùng lúc (FR-ORD-01, M3 plan D-2). */
public interface OrderNumberPort {

    /**
     * Năm là năm hiện tại theo giờ cửa hàng (mặc định giờ Việt Nam); số lấy từ sequence, không quay
     * vòng.
     */
    OrderNumber next();
}
