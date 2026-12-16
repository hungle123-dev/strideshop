package com.strideshop.catalog.application.service;

import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.strideshop.catalog.application.dto.AddSkuCommand;
import com.strideshop.catalog.application.dto.AdminProductView;
import com.strideshop.catalog.application.port.driven.ProductRepositoryPort;
import com.strideshop.catalog.application.port.driving.AddSkuUseCase;
import com.strideshop.catalog.domain.exception.ColorwayNotFoundException;
import com.strideshop.inventory.application.port.driving.OpenStockUseCase;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class AddSkuService implements AddSkuUseCase {

    private final ProductEditor editor;
    private final ProductRepositoryPort products;
    private final OpenStockUseCase openStock;

    @Override
    @Transactional
    public AdminProductView execute(AddSkuCommand command) {
        UUID colorwayId = command.colorwayId();
        UUID productId =
                products.findIdByColorwayId(colorwayId)
                        .orElseThrow(() -> new ColorwayNotFoundException(colorwayId));
        return editor.edit(
                productId,
                command.version(),
                command.adminId(),
                "sku-added",
                product -> openStock.open(product.addSku(colorwayId, command.size()).getId()));
    }
}
