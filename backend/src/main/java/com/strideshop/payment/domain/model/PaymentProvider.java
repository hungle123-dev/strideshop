package com.strideshop.payment.domain.model;

/**
 * Cổng nhận tiền cho một lần thử. {@code FAKE} là cổng giả khi không có key Stripe (local, test,
 * CI; M3 plan D-4), không bao giờ thu tiền thật.
 */
public enum PaymentProvider {
    STRIPE,
    FAKE
}
