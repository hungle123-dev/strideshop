package com.strideshop.inventory.application.dto;

/**
 * Mức tồn kho của một cỡ cho module khác (catalog, cart). Ở lớp application để module khác dùng
 * được mà không đụng {@code inventory.domain}; con số chính xác không ra khỏi inventory (docs/06
 * §4.1).
 */
public enum Availability {
    IN_STOCK,
    LOW,
    OUT
}
