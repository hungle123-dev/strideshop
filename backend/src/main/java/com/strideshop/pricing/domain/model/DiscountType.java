package com.strideshop.pricing.domain.model;

public enum DiscountType {
    /** Giảm theo phần trăm số tiền được áp dụng, ví dụ 10%. */
    PERCENT,
    /** Giảm một số tiền cố định, không vượt số tiền được áp dụng. */
    FIXED
}
