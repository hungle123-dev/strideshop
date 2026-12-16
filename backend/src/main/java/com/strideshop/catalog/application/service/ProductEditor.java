package com.strideshop.catalog.application.service;

import java.util.UUID;
import java.util.function.Consumer;

import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import com.strideshop.catalog.application.dto.AdminProductView;
import com.strideshop.catalog.application.port.driven.ProductRepositoryPort;
import com.strideshop.catalog.domain.exception.ProductNotFoundException;
import com.strideshop.catalog.domain.model.Product;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Các bước chung của mọi lần sửa sản phẩm (ADM-01): giành quyền sửa theo {@code version}, để domain
 * đổi và kiểm luật, lưu, ghi log ai làm gì. Domain từ chối thì transaction lùi lại, {@code version}
 * như cũ.
 */
@Slf4j
@Component
@RequiredArgsConstructor
class ProductEditor {

    private final ProductRepositoryPort products;

    @Transactional(propagation = Propagation.MANDATORY)
    public AdminProductView edit(
            UUID productId, long version, UUID adminId, String action, Consumer<Product> change) {
        Product product =
                products.claimForEdit(productId, version, adminId)
                        .orElseThrow(() -> new ProductNotFoundException(productId));
        change.accept(product);
        Product saved = products.save(product);
        log.info("catalog.product.{} id={} by={}", action, productId, adminId);
        return AdminProductView.of(saved);
    }
}
