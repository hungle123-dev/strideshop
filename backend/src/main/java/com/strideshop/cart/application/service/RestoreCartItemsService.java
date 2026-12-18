package com.strideshop.cart.application.service;

import java.time.Clock;
import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.strideshop.cart.application.port.driven.CartRepositoryPort;
import com.strideshop.cart.application.port.driving.RestoreCartItemsUseCase;
import com.strideshop.cart.domain.model.Cart;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
@RequiredArgsConstructor
public class RestoreCartItemsService implements RestoreCartItemsUseCase {

    private final CartRepositoryPort carts;
    private final Clock clock;

    @Override
    @Transactional
    public void restore(UUID customerId, UUID guestCartId, Map<UUID, Integer> items) {
        Instant now = Instant.now(clock);
        Optional<Cart> found = cartOf(customerId, guestCartId, now);
        if (found.isEmpty()) {
            log.info("cart.restore.skipped cart={}: gone", guestCartId);
            return;
        }
        Cart cart = found.get();
        items.forEach((skuId, quantity) -> cart.putBack(skuId, quantity, now));
        carts.save(cart);
    }

    private Optional<Cart> cartOf(UUID customerId, UUID guestCartId, Instant now) {
        if (customerId != null) {
            return Optional.of(
                    carts.findByCustomerId(customerId)
                            .orElseGet(() -> Cart.forCustomer(customerId, now)));
        }
        if (guestCartId == null) {
            return Optional.empty();
        }
        return carts.findById(guestCartId).filter(Cart::isGuest);
    }
}
