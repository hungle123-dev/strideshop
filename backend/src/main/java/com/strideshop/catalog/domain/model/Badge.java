package com.strideshop.catalog.domain.model;

/**
 * Nhãn marketing trên card. {@link #NEW} tự tính từ ngày phát hành (FR-CAT-07), còn lại admin gán.
 */
public enum Badge {
    NEW,
    BEST_SELLER,
    AWARD_WINNING,
    BEST_SELLING_GIFT,
    TRENDING
}
