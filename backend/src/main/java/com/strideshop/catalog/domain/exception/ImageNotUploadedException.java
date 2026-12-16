package com.strideshop.catalog.domain.exception;

import com.strideshop.common.domain.error.ResourceConflictException;

/** URL đúng là của kho ảnh nhưng chưa có file: trình duyệt chưa tải lên xong, hoặc đã lỗi. */
public class ImageNotUploadedException extends ResourceConflictException {

    public ImageNotUploadedException(String url) {
        super("IMAGE_NOT_UPLOADED", "Image " + url + " has not been uploaded");
    }
}
