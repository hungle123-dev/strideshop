package com.strideshop.catalog.application.port.driven;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.strideshop.catalog.domain.model.Category;

public interface CategoryRepositoryPort {

    Category save(Category category);

    Optional<Category> findById(UUID id);

    /** Như {@link ProductRepositoryPort#claimForEdit}, cho danh mục. */
    Optional<Category> claimForEdit(UUID id, long version);

    Optional<Category> findBySlug(String slug);

    List<Category> findAll();
}
