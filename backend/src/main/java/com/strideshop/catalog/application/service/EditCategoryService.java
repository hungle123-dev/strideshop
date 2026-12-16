package com.strideshop.catalog.application.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.strideshop.catalog.application.dto.AdminCategoryView;
import com.strideshop.catalog.application.dto.EditCategoryCommand;
import com.strideshop.catalog.application.port.driven.CategoryRepositoryPort;
import com.strideshop.catalog.application.port.driving.EditCategoryUseCase;
import com.strideshop.catalog.domain.exception.CategoryNotFoundException;
import com.strideshop.catalog.domain.model.Category;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
@RequiredArgsConstructor
public class EditCategoryService implements EditCategoryUseCase {

    private final CategoryRepositoryPort categories;

    @Override
    @Transactional
    public AdminCategoryView execute(EditCategoryCommand command) {
        Category category =
                categories
                        .claimForEdit(command.categoryId(), command.version())
                        .orElseThrow(() -> new CategoryNotFoundException(command.categoryId()));
        category.edit(command.name(), command.sortOrder(), command.hidden());
        Category saved = categories.save(category);
        log.info("catalog.category.edited id={} by={}", saved.getId(), command.adminId());
        return AdminCategoryView.of(saved);
    }
}
