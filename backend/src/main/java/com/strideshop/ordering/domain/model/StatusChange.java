package com.strideshop.ordering.domain.model;

import java.time.Instant;
import java.util.UUID;

import com.strideshop.common.domain.util.Preconditions;

/**
 * Một dòng lịch sử trạng thái đơn (bảng {@code order_status_history}). {@code from} chỉ {@code
 * null} ở dòng đầu, lúc đặt đơn.
 *
 * @param by tài khoản đã đổi trạng thái: khách đặt hay huỷ đơn của mình, staff xử lý đơn (ORD-10).
 *     {@code null} khi không có tài khoản: hệ thống (cổng báo đã trả, job hết hạn) hoặc guest
 */
public record StatusChange(OrderStatus from, OrderStatus to, Instant at, String note, UUID by) {

    public StatusChange {
        Preconditions.requireNonNull(to, "to");
        Preconditions.requireNonNull(at, "at");
        note = note == null ? "" : note.strip();
    }

    /** Đổi bởi hệ thống hoặc guest. */
    public StatusChange(OrderStatus from, OrderStatus to, Instant at, String note) {
        this(from, to, at, note, null);
    }
}
