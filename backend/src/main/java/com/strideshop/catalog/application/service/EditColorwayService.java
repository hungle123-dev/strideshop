package com.strideshop.catalog.application.service;

import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.strideshop.catalog.application.dto.AdminProductView;
import com.strideshop.catalog.application.dto.EditColorwayCommand;
import com.strideshop.catalog.application.port.driven.ProductRepositoryPort;
import com.strideshop.catalog.application.port.driving.EditColorwayUseCase;
import com.strideshop.catalog.domain.exception.ColorwayNotFoundException;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class EditColorwayService implements EditColorwayUseCase {

    private final ProductEditor editor;
    private final ProductRepositoryPort products;

    @Override
    @Transactional
    public AdminProductView execute(EditColorwayCommand command) {
        UUID colorwayId = command.colorwayId();
        UUID productId =
                products.findIdByColorwayId(colorwayId)
                        .orElseThrow(() -> new ColorwayNotFoundException(colorwayId));
        return editor.edit(
                productId,
                command.version(),
                command.adminId(),
                "colorway-edited",
                product -> product.editColorway(colorwayId, command.details(), command.hidden()));
    }
}
