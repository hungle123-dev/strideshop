package com.strideshop.ordering.domain.model;

import java.time.Instant;

import com.strideshop.common.domain.util.Preconditions;

/**
 * Một dòng lịch sử trạng thái đơn (bảng {@code order_status_history}). {@code from} chỉ {@code
 * null} ở dòng đầu, lúc đặt đơn.
 */
public record StatusChange(OrderStatus from, OrderStatus to, Instant at, String note) {

    public StatusChange {
        Preconditions.requireNonNull(to, "to");
        Preconditions.requireNonNull(at, "at");
        note = note == null ? "" : note.strip();
    }
}
