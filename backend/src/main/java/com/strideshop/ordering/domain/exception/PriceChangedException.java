package com.strideshop.ordering.domain.exception;

import java.util.Map;

import com.strideshop.common.domain.error.ResourceConflictException;
import com.strideshop.common.domain.model.Money;

import lombok.Getter;

/**
 * Tổng tiền server vừa tính khác tổng khách đã thấy lúc bấm "Đặt hàng" (BD-12, ORD-11): giá, khuyến
 * mãi hay phí giao hàng đã đổi. Không đặt đơn, không giữ hàng. Body có cả hai con số để client báo
 * cho khách rồi tải lại báo giá; khách xác nhận bằng cách đặt lại với tổng mới.
 */
@Getter
public class PriceChangedException extends ResourceConflictException {

    private final Money expectedTotal;
    private final Money total;

    public PriceChangedException(Money expectedTotal, Money total) {
        super("PRICE_CHANGED", "Total is now " + total + ", not " + expectedTotal);
        this.expectedTotal = expectedTotal;
        this.total = total;
    }

    @Override
    public Map<String, Object> details() {
        return Map.of("expectedTotal", json(expectedTotal), "total", json(total));
    }

    /** Cùng dạng với tiền ở mọi chỗ khác của API: {@code { "amount", "currency" }} (docs/06 §1). */
    private static Map<String, Object> json(Money money) {
        return Map.of(
                "amount", money.amountMinor(), "currency", money.currency().getCurrencyCode());
    }
}
