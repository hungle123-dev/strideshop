package com.strideshop.catalog.application.dto;

import java.time.Instant;
import java.util.UUID;

/**
 * Lần sửa gần nhất của một sản phẩm, đọc từ DB.
 *
 * @param editorId {@code null} khi chưa ai sửa từ lúc tạo
 */
public record ProductLastEdit(UUID editorId, Instant at) {}
