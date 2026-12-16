package com.strideshop.catalog.application.service;

import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.strideshop.catalog.application.dto.AdminProductView;
import com.strideshop.catalog.application.dto.EditProductCommand;
import com.strideshop.catalog.application.port.driven.CategoryRepositoryPort;
import com.strideshop.catalog.application.port.driving.EditProductUseCase;
import com.strideshop.catalog.domain.exception.CategoryNotFoundException;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class EditProductService implements EditProductUseCase {

    private final ProductEditor editor;
    private final CategoryRepositoryPort categories;

    @Override
    @Transactional
    public AdminProductView execute(EditProductCommand command) {
        UUID categoryId = command.details().categoryId();
        if (categories.findById(categoryId).isEmpty()) {
            throw new CategoryNotFoundException(categoryId);
        }
        return editor.edit(
                command.productId(),
                command.version(),
                command.adminId(),
                "edited",
                product -> product.edit(command.details()));
    }
}
