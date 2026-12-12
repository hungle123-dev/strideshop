package com.strideshop.payment.application.dto;

/**
 * Trạng thái một lần thử ở cổng, gom theo việc payment phải làm (ADR-0010). Mỗi adapter đổi trạng
 * thái riêng của cổng sang đây.
 */
public enum ProviderPaymentStatus {
    /** Chưa thu được tiền, khách chưa trả hoặc thẻ bị từ chối. */
    OPEN,
    /** Cổng đang xử lý, tiền còn có thể về: chưa được hủy, hỏi lại sau. */
    PROCESSING,
    /** Đã thu tiền. */
    SUCCEEDED,
    /** Đã hủy hoặc hết hạn: tiền không thể về nữa. */
    CANCELED
}
