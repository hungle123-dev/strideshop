package com.strideshop.catalog.infrastructure.restapi.uidto.response;

import java.time.Instant;

import com.strideshop.catalog.application.dto.ImageUploadView;

/**
 * @param uploadUrl {@code PUT} file vào đây kèm header {@code Content-Type} là contentType
 * @param imageUrl gửi lại ở {@code PUT /admin/colorways/{id}/images} sau khi tải xong
 */
public record ImageUploadResponse(
        String uploadUrl, String contentType, String imageUrl, Instant expiresAt) {

    public static ImageUploadResponse from(ImageUploadView view) {
        return new ImageUploadResponse(
                view.uploadUrl().toString(), view.contentType(), view.imageUrl(), view.expiresAt());
    }
}
