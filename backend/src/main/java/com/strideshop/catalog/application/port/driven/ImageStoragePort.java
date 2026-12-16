package com.strideshop.catalog.application.port.driven;

import java.util.Optional;

import com.strideshop.catalog.application.dto.PresignedUpload;
import com.strideshop.catalog.application.dto.StoredImage;
import com.strideshop.catalog.domain.model.ImageKey;

/**
 * Kho ảnh (M5 plan Q-3). File đi thẳng giữa trình duyệt và kho, không qua backend. Kho không trả
 * lời thì {@link com.strideshop.catalog.domain.exception.ImageStorageUnavailableException} (503).
 */
public interface ImageStoragePort {

    /** Cho phép tải đúng một file: đúng tên, đúng loại và đúng số byte này. */
    PresignedUpload presignUpload(ImageKey key, long sizeBytes);

    /** Rỗng khi chưa có file. */
    Optional<StoredImage> find(ImageKey key);
}
