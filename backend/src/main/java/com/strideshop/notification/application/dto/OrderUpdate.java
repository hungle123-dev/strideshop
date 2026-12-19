package com.strideshop.notification.application.dto;

/**
 * Bốn lúc khách được báo về đơn (NOTI-01, FR-ORD-08). {@code PROCESSING} (kho đang đóng gói) và các
 * bước trả hàng không gửi email: khách không cần làm gì, trang đơn vẫn hiện đúng.
 */
public enum OrderUpdate {
    /** COD vừa đặt, hoặc thẻ vừa trả (BD-13). */
    CONFIRMED,
    SHIPPED,
    DELIVERED,
    CANCELLED
}
