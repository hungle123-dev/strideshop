package com.strideshop.catalog.domain.exception;

import com.strideshop.common.domain.error.ResourceConflictException;

public class CategorySlugTakenException extends ResourceConflictException {

    public CategorySlugTakenException(String slug) {
        super("CATEGORY_SLUG_TAKEN", "A category with slug " + slug + " already exists");
    }
}
