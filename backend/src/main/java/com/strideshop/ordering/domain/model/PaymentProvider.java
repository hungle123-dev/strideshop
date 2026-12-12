package com.strideshop.ordering.domain.model;

/**
 * Nơi xử lý thanh toán thẻ. {@code FAKE} là cổng giả khi không có key Stripe (local, test, CI; M3
 * plan D-4), không bao giờ thu tiền thật.
 */
public enum PaymentProvider {
    STRIPE,
    FAKE
}
