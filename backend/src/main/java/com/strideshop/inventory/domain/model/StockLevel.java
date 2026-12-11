package com.strideshop.inventory.domain.model;

/** Mức tồn kho khách nhìn thấy theo từng cỡ; con số chính xác chỉ dùng nội bộ (docs/06 §4.1). */
public enum StockLevel {
    IN_STOCK,
    LOW,
    OUT
}
