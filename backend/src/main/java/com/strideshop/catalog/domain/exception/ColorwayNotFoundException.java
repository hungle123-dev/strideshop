package com.strideshop.catalog.domain.exception;

import java.util.UUID;

import com.strideshop.common.domain.error.ResourceNotFoundException;

public class ColorwayNotFoundException extends ResourceNotFoundException {

    public ColorwayNotFoundException(UUID id) {
        super("COLORWAY_NOT_FOUND", "No colorway has id " + id);
    }
}
