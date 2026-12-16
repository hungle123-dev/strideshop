package com.strideshop.catalog.infrastructure.adapter;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import com.strideshop.catalog.application.port.driven.CategoryRepositoryPort;
import com.strideshop.catalog.domain.exception.CategorySlugTakenException;
import com.strideshop.catalog.domain.model.Category;
import com.strideshop.catalog.infrastructure.persistence.entity.CategoryJpaEntity;
import com.strideshop.catalog.infrastructure.persistence.repository.CategoryJpaRepository;
import com.strideshop.common.jpa.ConstraintViolations;

import lombok.RequiredArgsConstructor;

@Component
@RequiredArgsConstructor
public class CategoryPersistenceAdapter implements CategoryRepositoryPort {

    private final CategoryJpaRepository categories;

    @Override
    @Transactional
    public Category save(Category category) {
        CategoryJpaEntity entity =
                categories.findById(category.getId()).orElseGet(CategoryJpaEntity::new);
        entity.setId(category.getId());
        entity.setParentId(category.getParentId());
        entity.setSlug(category.getSlug());
        entity.setName(category.getName());
        entity.setPath(category.getPath());
        entity.setSortOrder(category.getSortOrder());
        entity.setHidden(category.isHidden());
        try {
            return toDomain(categories.saveAndFlush(entity));
        } catch (DataIntegrityViolationException e) {
            if (ConstraintViolations.isViolationOf(e, "uk_category_slug")
                    || ConstraintViolations.isViolationOf(e, "uk_category_path")) {
                throw new CategorySlugTakenException(category.getSlug());
            }
            throw e;
        }
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<Category> findById(UUID id) {
        return categories.findById(id).map(this::toDomain);
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public Optional<Category> claimForEdit(UUID id, long version) {
        boolean claimed = categories.claim(id, version) == 1;
        Optional<Category> stored = findById(id);
        if (!claimed && stored.isPresent()) {
            throw new OptimisticLockingFailureException(
                    "Category " + id + " is no longer at version " + version);
        }
        return stored;
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<Category> findBySlug(String slug) {
        return categories.findBySlug(slug).map(this::toDomain);
    }

    @Override
    @Transactional(readOnly = true)
    public List<Category> findAll() {
        return categories.findAll().stream().map(this::toDomain).toList();
    }

    private Category toDomain(CategoryJpaEntity entity) {
        return Category.builder()
                .id(entity.getId())
                .parentId(entity.getParentId())
                .slug(entity.getSlug())
                .name(entity.getName())
                .path(entity.getPath())
                .sortOrder(entity.getSortOrder())
                .hidden(entity.isHidden())
                .version(entity.getVersion())
                .build();
    }
}
