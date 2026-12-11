package com.strideshop.ordering.domain.model;

/** Cách khách thanh toán (FR-CHK-06). */
public enum PaymentMethod {
    /** Thẻ qua Stripe; đơn chờ webhook thanh toán. */
    CARD,
    /** Trả tiền khi nhận hàng; đơn được xác nhận ngay. */
    COD
}
