package com.strideshop.catalog.application.port.driven;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.strideshop.catalog.domain.model.Category;

public interface CategoryRepositoryPort {

    Category save(Category category);

    Optional<Category> findById(UUID id);

    Optional<Category> findBySlug(String slug);

    List<Category> findAll();
}
