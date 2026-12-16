package com.strideshop.catalog.application.service;

import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.strideshop.catalog.application.dto.AdminProductView;
import com.strideshop.catalog.application.dto.EditSkuCommand;
import com.strideshop.catalog.application.port.driven.ProductRepositoryPort;
import com.strideshop.catalog.application.port.driving.EditSkuUseCase;
import com.strideshop.catalog.domain.exception.CatalogSkuNotFoundException;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class EditSkuService implements EditSkuUseCase {

    private final ProductEditor editor;
    private final ProductRepositoryPort products;

    @Override
    @Transactional
    public AdminProductView execute(EditSkuCommand command) {
        UUID skuId = command.skuId();
        UUID productId =
                products.findIdBySkuId(skuId)
                        .orElseThrow(() -> new CatalogSkuNotFoundException(skuId));
        return editor.edit(
                productId,
                command.version(),
                command.adminId(),
                "sku-edited",
                product -> product.changeSkuVisibility(skuId, command.hidden()));
    }
}
