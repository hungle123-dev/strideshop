package com.strideshop.catalog.application.service;

import java.time.Clock;
import java.time.Instant;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.strideshop.catalog.application.dto.AdminProductView;
import com.strideshop.catalog.application.dto.ChangeProductStatusCommand;
import com.strideshop.catalog.application.port.driving.ChangeProductStatusUseCase;
import com.strideshop.catalog.domain.model.Product;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class ChangeProductStatusService implements ChangeProductStatusUseCase {

    private final ProductEditor editor;
    private final Clock clock;

    @Override
    @Transactional
    public AdminProductView publish(ChangeProductStatusCommand command) {
        Instant now = Instant.now(clock);
        return editor.edit(
                command.productId(),
                command.version(),
                command.adminId(),
                "published",
                product -> product.publish(now));
    }

    @Override
    @Transactional
    public AdminProductView archive(ChangeProductStatusCommand command) {
        return editor.edit(
                command.productId(),
                command.version(),
                command.adminId(),
                "archived",
                Product::archive);
    }
}
