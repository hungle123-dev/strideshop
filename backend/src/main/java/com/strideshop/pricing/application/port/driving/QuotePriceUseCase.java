package com.strideshop.pricing.application.port.driving;

import com.strideshop.pricing.application.dto.PriceQuoteView;
import com.strideshop.pricing.application.dto.QuotePriceCommand;

/** Module khác (ordering) tính tổng tiền qua đây, không gọi thẳng {@code pricing.domain}. */
public interface QuotePriceUseCase {

    /**
     * Chạy chuỗi rule chuẩn: subtotal → mã giảm giá (chưa có ở M3, D-9) → phí giao hàng.
     *
     * @throws IllegalArgumentException khi không có dòng nào hoặc các dòng khác loại tiền
     */
    PriceQuoteView quote(QuotePriceCommand command);
}
