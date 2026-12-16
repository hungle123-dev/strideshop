package com.strideshop.ordering.application.port.driven;

import com.strideshop.ordering.domain.model.OrderNumber;

/** Cấp mã đơn mới, không trùng kể cả khi nhiều checkout chạy cùng lúc (FR-ORD-01, M3 plan D-2). */
public interface OrderNumberPort {

    /**
     * Năm là năm hiện tại theo giờ cửa hàng (mặc định giờ Việt Nam); số đếm lại từ 1 mỗi năm
     * (ORD-12). Chạy trong transaction đặt đơn và giữ khóa bộ đếm của năm tới khi transaction đó
     * kết thúc: gọi sau khi đã khóa tồn kho, để mọi checkout khóa theo cùng một thứ tự.
     */
    OrderNumber next();
}
