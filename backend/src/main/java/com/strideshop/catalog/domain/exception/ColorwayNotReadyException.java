package com.strideshop.catalog.domain.exception;

import com.strideshop.common.domain.error.ResourceConflictException;

/** Colorway sắp hiện ra cho khách mà chưa có ảnh hoặc chưa có size đang hiện. */
public class ColorwayNotReadyException extends ResourceConflictException {

    public ColorwayNotReadyException(String colorwayCode) {
        super(
                "COLORWAY_NOT_READY",
                "Colorway " + colorwayCode + " needs an image and a visible size to be shown");
    }
}
