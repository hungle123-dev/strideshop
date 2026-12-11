package com.strideshop.ordering.domain.model;

import java.util.EnumSet;
import java.util.Map;
import java.util.Set;

/**
 * Vòng đời đơn hàng (docs/03 §4). Các chuyển trạng thái hợp lệ nằm chung một bảng để dễ đọc và
 * test.
 */
public enum OrderStatus {
    PENDING_PAYMENT,
    CONFIRMED_COD,
    PAID,
    PROCESSING,
    SHIPPED,
    DELIVERED,
    RETURN_REQUESTED,
    RETURNED,
    CANCELLED,
    EXPIRED;

    private static final Map<OrderStatus, Set<OrderStatus>> ALLOWED =
            Map.of(
                    PENDING_PAYMENT, EnumSet.of(PAID, CONFIRMED_COD, EXPIRED, CANCELLED),
                    CONFIRMED_COD, EnumSet.of(PROCESSING, CANCELLED),
                    PAID, EnumSet.of(PROCESSING, CANCELLED),
                    PROCESSING, EnumSet.of(SHIPPED),
                    SHIPPED, EnumSet.of(DELIVERED),
                    DELIVERED, EnumSet.of(RETURN_REQUESTED),
                    RETURN_REQUESTED, EnumSet.of(RETURNED));

    public boolean canTransitionTo(OrderStatus next) {
        return ALLOWED.getOrDefault(this, Set.of()).contains(next);
    }

    /** Không có chuyển trạng thái nào đi ra từ trạng thái này. */
    public boolean isTerminal() {
        return !ALLOWED.containsKey(this);
    }
}
