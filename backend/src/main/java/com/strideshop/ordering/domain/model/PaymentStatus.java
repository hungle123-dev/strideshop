package com.strideshop.ordering.domain.model;

/** Trạng thái một lần thu tiền thẻ. ORD-05 chỉ tạo {@code PENDING}; webhook (ORD-06) đổi tiếp. */
public enum PaymentStatus {
    /** Đã tạo PaymentIntent, chờ khách nhập thẻ và cổng xác nhận. */
    PENDING,
    SUCCEEDED,
    FAILED
}
