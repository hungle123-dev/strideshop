package com.strideshop.catalog.application.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.strideshop.catalog.application.dto.AddColorwayCommand;
import com.strideshop.catalog.application.dto.AdminProductView;
import com.strideshop.catalog.application.port.driving.AddColorwayUseCase;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class AddColorwayService implements AddColorwayUseCase {

    private final ProductEditor editor;

    @Override
    @Transactional
    public AdminProductView execute(AddColorwayCommand command) {
        return editor.edit(
                command.productId(),
                command.version(),
                command.adminId(),
                "colorway-added",
                product -> product.addColorway(command.code(), command.details()));
    }
}
