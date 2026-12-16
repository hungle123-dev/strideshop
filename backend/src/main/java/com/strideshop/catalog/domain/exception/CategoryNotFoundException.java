package com.strideshop.catalog.domain.exception;

import java.util.UUID;

import com.strideshop.common.domain.error.ResourceNotFoundException;

public class CategoryNotFoundException extends ResourceNotFoundException {

    public CategoryNotFoundException(UUID id) {
        super("CATEGORY_NOT_FOUND", "No category has id " + id);
    }
}
