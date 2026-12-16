package com.strideshop.catalog.application.service;

import java.util.List;
import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.strideshop.catalog.application.dto.AdminProductFilter;
import com.strideshop.catalog.application.dto.AdminProductSummaryView;
import com.strideshop.catalog.application.dto.AdminProductView;
import com.strideshop.catalog.application.port.driven.AdminProductReadPort;
import com.strideshop.catalog.application.port.driven.ProductRepositoryPort;
import com.strideshop.catalog.application.port.driving.AdminProductQueryUseCase;
import com.strideshop.catalog.domain.exception.ProductNotFoundException;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class AdminProductQueryService implements AdminProductQueryUseCase {

    private final AdminProductReadPort listing;
    private final ProductRepositoryPort products;

    @Override
    @Transactional(readOnly = true)
    public Page<AdminProductSummaryView> list(AdminProductFilter filter, int page, int size) {
        PageRequest request = PageRequest.of(page, size);
        long total = listing.count(filter);
        List<AdminProductSummaryView> content =
                request.getOffset() < total
                        ? listing.findPage(filter, request.getOffset(), size)
                        : List.of();
        return new PageImpl<>(content, request, total);
    }

    @Override
    @Transactional(readOnly = true)
    public AdminProductView get(UUID productId) {
        return products.findById(productId)
                .map(AdminProductView::of)
                .orElseThrow(() -> new ProductNotFoundException(productId));
    }
}
