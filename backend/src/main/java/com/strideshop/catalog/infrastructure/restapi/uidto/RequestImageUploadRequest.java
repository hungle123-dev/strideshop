package com.strideshop.catalog.infrastructure.restapi.uidto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;

import com.strideshop.catalog.application.dto.RequestImageUploadCommand;
import com.strideshop.catalog.domain.model.ImageFormat;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * {@code POST /admin/media/presigned-upload}.
 *
 * @param sizeBytes đúng số byte của file, tối đa 5 MB; tải file khác cỡ này thì kho ảnh từ chối
 */
public record RequestImageUploadRequest(
        @NotBlank @Schema(
                        example = "image/webp",
                        allowableValues = {"image/jpeg", "image/png", "image/webp"})
                String contentType,
        @Positive @Max(ImageFormat.MAX_BYTES) long sizeBytes) {

    public RequestImageUploadCommand toCommand() {
        return new RequestImageUploadCommand(contentType, sizeBytes);
    }
}
