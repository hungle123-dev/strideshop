package com.strideshop.payment.domain.model;

/**
 * Trạng thái một lần thử ở cổng (docs/03 §4.2). Thẻ bị từ chối không phải một trạng thái: khách thử
 * lại trên cùng lần thử (BD-14).
 */
public enum AttemptStatus {
    /** Cổng đã tạo, chờ khách trả: tiền còn có thể về. */
    OPEN,
    /** Cổng đã thu tiền. */
    SUCCEEDED,
    /** Cổng xác nhận đã hủy hoặc hết hạn: tiền không thể về cho lần thử này. */
    CANCELED,
    /** Đã hoàn toàn bộ, tối đa một lần (BD-11, BD-16). */
    REFUNDED
}
