package com.strideshop.cart.application.service;

import java.time.Clock;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.strideshop.cart.application.port.driven.CartRepositoryPort;
import com.strideshop.cart.application.port.driving.RemovePurchasedItemsUseCase;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class RemovePurchasedItemsService implements RemovePurchasedItemsUseCase {

    private final CartRepositoryPort carts;
    private final Clock clock;

    @Override
    @Transactional
    public void remove(UUID cartId, Map<UUID, Integer> purchased) {
        if (cartId == null) {
            return;
        }
        carts.findById(cartId)
                .ifPresent(
                        cart -> {
                            Instant now = Instant.now(clock);
                            purchased.forEach(
                                    (skuId, quantity) -> cart.takeOut(skuId, quantity, now));
                            carts.save(cart);
                        });
    }
}
