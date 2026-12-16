package com.strideshop.catalog.infrastructure.adapter;

import java.util.Optional;

import com.strideshop.catalog.application.dto.PresignedUpload;
import com.strideshop.catalog.application.dto.StoredImage;
import com.strideshop.catalog.application.port.driven.ImageStoragePort;
import com.strideshop.catalog.domain.exception.ImageStorageUnavailableException;
import com.strideshop.catalog.domain.model.ImageKey;

/** Dùng khi chưa cấu hình kho ảnh: mọi thao tác trả 503. */
public class UnconfiguredImageStorageAdapter implements ImageStoragePort {

    @Override
    public PresignedUpload presignUpload(ImageKey key, long sizeBytes) {
        throw notConfigured();
    }

    @Override
    public Optional<StoredImage> find(ImageKey key) {
        throw notConfigured();
    }

    private static ImageStorageUnavailableException notConfigured() {
        return new ImageStorageUnavailableException("Image storage is not configured");
    }
}
