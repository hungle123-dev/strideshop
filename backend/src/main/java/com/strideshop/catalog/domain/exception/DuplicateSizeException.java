package com.strideshop.catalog.domain.exception;

import com.strideshop.common.domain.error.ResourceConflictException;

public class DuplicateSizeException extends ResourceConflictException {

    public DuplicateSizeException(String colorwayCode, String sizeLabel) {
        super("DUPLICATE_SIZE", "Colorway " + colorwayCode + " already has size " + sizeLabel);
    }
}
