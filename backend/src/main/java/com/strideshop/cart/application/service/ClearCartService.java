package com.strideshop.cart.application.service;

import java.time.Clock;
import java.time.Instant;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.strideshop.cart.application.port.driven.CartRepositoryPort;
import com.strideshop.cart.application.port.driving.ClearCartUseCase;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class ClearCartService implements ClearCartUseCase {

    private final CartRepositoryPort carts;
    private final Clock clock;

    @Override
    @Transactional
    public void clear(UUID cartId) {
        if (cartId == null) {
            return;
        }
        carts.findById(cartId)
                .ifPresent(
                        cart -> {
                            cart.clear(Instant.now(clock));
                            carts.save(cart);
                        });
    }
}
