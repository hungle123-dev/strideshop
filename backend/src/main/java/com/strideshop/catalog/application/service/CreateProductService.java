package com.strideshop.catalog.application.service;

import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.strideshop.catalog.application.dto.AdminProductView;
import com.strideshop.catalog.application.dto.CreateProductCommand;
import com.strideshop.catalog.application.port.driven.CategoryRepositoryPort;
import com.strideshop.catalog.application.port.driven.ProductRepositoryPort;
import com.strideshop.catalog.application.port.driving.CreateProductUseCase;
import com.strideshop.catalog.domain.exception.CategoryNotFoundException;
import com.strideshop.catalog.domain.model.Product;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
@RequiredArgsConstructor
public class CreateProductService implements CreateProductUseCase {

    private final ProductRepositoryPort products;
    private final CategoryRepositoryPort categories;

    @Override
    @Transactional
    public AdminProductView execute(CreateProductCommand command) {
        UUID categoryId = command.details().categoryId();
        if (categories.findById(categoryId).isEmpty()) {
            throw new CategoryNotFoundException(categoryId);
        }
        Product saved = products.save(Product.draft(command.details()));
        log.info("catalog.product.created id={} by={}", saved.getId(), command.adminId());
        return AdminProductView.of(saved);
    }
}
