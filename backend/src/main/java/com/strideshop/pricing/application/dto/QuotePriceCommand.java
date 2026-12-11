package com.strideshop.pricing.application.dto;

import java.util.List;
import java.util.UUID;

import com.strideshop.common.application.dto.MoneyView;

/**
 * Đầu vào tính giá từ module khác (checkout). Giá đơn vị là giá hiện tại do module gọi lấy từ
 * catalog; pricing không đọc catalog.
 *
 * @param member khách đã đăng nhập (miễn phí giao hàng, FR-CHK-10); luôn {@code false} tới M4
 */
public record QuotePriceCommand(List<Line> lines, boolean member) {

    /** Một dòng cần định giá. */
    public record Line(
            UUID skuId,
            UUID categoryId,
            MoneyView unitPrice,
            int quantity,
            boolean promotionExcluded) {}
}
