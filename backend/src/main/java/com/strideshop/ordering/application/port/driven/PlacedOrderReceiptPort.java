package com.strideshop.ordering.application.port.driven;

import com.strideshop.ordering.application.dto.PlacedOrderView;

/**
 * Giữ lại câu trả lời cho lần đặt này, cùng transaction với đơn (TD-14, FR-CHK-05): khách gửi lại
 * đúng yêu cầu đó thì nhận lại được mã đơn, kể cả khi app chết ngay sau commit.
 */
public interface PlacedOrderReceiptPort {

    void keep(PlacedOrderView order);
}
