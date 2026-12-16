package com.strideshop.catalog.application.dto;

import java.time.Instant;

/**
 * Ai sửa sản phẩm gần nhất, lúc nào.
 *
 * @param email {@code null} khi chưa ai sửa từ lúc tạo
 */
public record ProductLastEditView(String email, Instant at) {}
