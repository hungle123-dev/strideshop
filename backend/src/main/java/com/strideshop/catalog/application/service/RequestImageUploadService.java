package com.strideshop.catalog.application.service;

import org.springframework.stereotype.Service;

import com.strideshop.catalog.application.dto.ImageUploadView;
import com.strideshop.catalog.application.dto.PresignedUpload;
import com.strideshop.catalog.application.dto.RequestImageUploadCommand;
import com.strideshop.catalog.application.port.driven.ImageStoragePort;
import com.strideshop.catalog.application.port.driving.RequestImageUploadUseCase;
import com.strideshop.catalog.domain.model.ImageFormat;
import com.strideshop.catalog.domain.model.ImageKey;

import lombok.RequiredArgsConstructor;

/** Không ghi gì vào DB: ảnh chỉ thuộc về sản phẩm khi được gắn vào colorway. */
@Service
@RequiredArgsConstructor
public class RequestImageUploadService implements RequestImageUploadUseCase {

    private final ImageStoragePort storage;

    @Override
    public ImageUploadView execute(RequestImageUploadCommand command) {
        ImageKey key = ImageKey.generate(ImageFormat.ofContentType(command.contentType()));
        PresignedUpload upload = storage.presignUpload(key, command.sizeBytes());
        return new ImageUploadView(
                upload.url(), key.getFormat().getContentType(), key.toUrl(), upload.expiresAt());
    }
}
