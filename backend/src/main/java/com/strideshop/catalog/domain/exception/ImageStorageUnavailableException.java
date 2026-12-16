package com.strideshop.catalog.domain.exception;

import com.strideshop.common.domain.error.ServiceUnavailableException;

public class ImageStorageUnavailableException extends ServiceUnavailableException {

    public ImageStorageUnavailableException(String message) {
        super("IMAGE_STORAGE_UNAVAILABLE", message);
    }
}
