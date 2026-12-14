package com.strideshop.ordering.application.dto;

import java.util.UUID;

/**
 * Người đang đòi mở một đơn (ORD-08). Đơn của tài khoản mở bằng tài khoản, đơn guest mở bằng token;
 * luật ở {@code OrderAccess}.
 *
 * @param customerId tài khoản trong access token; {@code null} khi chưa đăng nhập
 * @param guestToken giá trị cookie {@code order_access}; {@code null} khi không có
 */
public record OrderViewer(UUID customerId, String guestToken) {

    public static OrderViewer customer(UUID customerId) {
        return new OrderViewer(customerId, null);
    }

    /** Che {@code guestToken} khi ghi log. */
    @Override
    public String toString() {
        return "OrderViewer[customerId=" + customerId + "]";
    }
}
