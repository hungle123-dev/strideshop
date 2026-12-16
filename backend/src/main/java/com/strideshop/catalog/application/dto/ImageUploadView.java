package com.strideshop.catalog.application.dto;

import java.net.URI;
import java.time.Instant;

/**
 * @param uploadUrl trình duyệt {@code PUT} file vào đây, kèm {@code Content-Type} là contentType
 * @param imageUrl địa chỉ của ảnh sau khi tải xong, dùng khi gắn vào colorway
 */
public record ImageUploadView(
        URI uploadUrl, String contentType, String imageUrl, Instant expiresAt) {}
