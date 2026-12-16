package com.strideshop.catalog.application.service;

import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.strideshop.catalog.application.dto.AdminCategoryView;
import com.strideshop.catalog.application.dto.CreateCategoryCommand;
import com.strideshop.catalog.application.port.driven.CategoryRepositoryPort;
import com.strideshop.catalog.application.port.driving.CreateCategoryUseCase;
import com.strideshop.catalog.domain.exception.CategoryNotFoundException;
import com.strideshop.catalog.domain.model.Category;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
@RequiredArgsConstructor
public class CreateCategoryService implements CreateCategoryUseCase {

    private final CategoryRepositoryPort categories;

    @Override
    @Transactional
    public AdminCategoryView execute(CreateCategoryCommand command) {
        Category category =
                command.parentId() == null
                        ? Category.root(command.name(), command.sortOrder())
                        : Category.childOf(
                                parent(command.parentId()), command.name(), command.sortOrder());
        Category saved = categories.save(category);
        log.info("catalog.category.created id={} by={}", saved.getId(), command.adminId());
        return AdminCategoryView.of(saved);
    }

    private Category parent(UUID id) {
        return categories.findById(id).orElseThrow(() -> new CategoryNotFoundException(id));
    }
}
