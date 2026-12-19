package com.strideshop.cart.application.service;

import java.time.Clock;
import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.strideshop.cart.application.port.driven.CartRepositoryPort;
import com.strideshop.cart.application.port.driven.MergedCartsPort;
import com.strideshop.cart.application.port.driving.RestoreCartItemsUseCase;
import com.strideshop.cart.domain.model.Cart;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
@RequiredArgsConstructor
public class RestoreCartItemsService implements RestoreCartItemsUseCase {

    private final CartRepositoryPort carts;
    private final MergedCartsPort mergedCarts;
    private final Clock clock;

    @Override
    @Transactional
    public void restore(
            String orderNumber, UUID customerId, UUID guestCartId, Map<UUID, Integer> items) {
        Instant now = Instant.now(clock);
        Optional<Cart> found = cartOf(customerId, guestCartId, now);
        if (found.isEmpty()) {
            log.info("cart.restore.skipped order={} cart={}: gone", orderNumber, guestCartId);
            return;
        }
        Cart cart = found.get();
        cart.restore(orderNumber, items, now);
        carts.save(cart);
    }

    /**
     * Thành viên: giỏ của tài khoản, chưa có thì tạo. Khách vãng lai: đúng giỏ đã đặt; khách đã
     * đăng nhập trên trình duyệt đó (REV-08) thì giỏ ấy đã thành giỏ của tài khoản (giữ id), hoặc
     * đã gộp vào giỏ của tài khoản rồi bị xóa ({@link MergedCartsPort}): về giỏ của tài khoản.
     */
    private Optional<Cart> cartOf(UUID customerId, UUID guestCartId, Instant now) {
        if (customerId != null) {
            return Optional.of(customerCart(customerId, now));
        }
        if (guestCartId == null) {
            return Optional.empty();
        }
        Optional<Cart> same = carts.findById(guestCartId);
        if (same.isPresent()) {
            return same;
        }
        return mergedCarts.customerOf(guestCartId).map(owner -> customerCart(owner, now));
    }

    private Cart customerCart(UUID customerId, Instant now) {
        return carts.findByCustomerId(customerId)
                .orElseGet(() -> Cart.forCustomer(customerId, now));
    }
}
