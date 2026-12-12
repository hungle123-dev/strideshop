package com.strideshop.ordering.domain.model;

/**
 * Trạng thái một lần thu tiền thẻ (docs/03 §4.2). Thẻ bị từ chối không phải một trạng thái: khách
 * thử lại trên cùng PaymentIntent (BD-14).
 */
public enum PaymentStatus {
    /** Đã tạo PaymentIntent, chờ khách nhập thẻ và cổng xác nhận. */
    PENDING,
    /** Cổng báo đã thu tiền ({@code payment_intent.succeeded}). */
    SUCCEEDED,
    /** PaymentIntent đã hủy trước khi thu được tiền: đơn hết hạn hoặc bị thay (ORD-07). */
    CANCELED,
    /** Đã hoàn toàn bộ, tối đa một lần (BD-11, BD-16). */
    REFUNDED
}
