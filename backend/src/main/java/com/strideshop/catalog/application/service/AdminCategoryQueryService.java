package com.strideshop.catalog.application.service;

import java.util.Comparator;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.strideshop.catalog.application.dto.AdminCategoryView;
import com.strideshop.catalog.application.port.driven.CategoryRepositoryPort;
import com.strideshop.catalog.application.port.driving.AdminCategoryQueryUseCase;
import com.strideshop.catalog.domain.model.Category;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class AdminCategoryQueryService implements AdminCategoryQueryUseCase {

    private final CategoryRepositoryPort categories;

    @Override
    @Transactional(readOnly = true)
    public List<AdminCategoryView> list() {
        return categories.findAll().stream()
                .sorted(Comparator.comparing(Category::getPath))
                .map(AdminCategoryView::of)
                .toList();
    }
}
