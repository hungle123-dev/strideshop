package com.strideshop.cart.application.service;

import java.util.Optional;

import org.springframework.stereotype.Component;

import com.strideshop.cart.application.dto.CartOwner;
import com.strideshop.cart.application.port.driven.CartRepositoryPort;
import com.strideshop.cart.domain.model.Cart;

import lombok.RequiredArgsConstructor;

/**
 * Nơi duy nhất quyết định ai mở được giỏ nào (M4 plan D-7). Giỏ đã thuộc về tài khoản thì cookie
 * không mở được nữa: đăng xuất trên máy chung, người sau còn giữ cookie cũ vẫn chỉ thấy giỏ rỗng.
 */
@Component
@RequiredArgsConstructor
class CartFinder {

    private final CartRepositoryPort carts;

    Optional<Cart> find(CartOwner owner) {
        if (owner.isSignedIn()) {
            return carts.findByCustomerId(owner.customerId());
        }
        if (owner.guestCartId() == null) {
            return Optional.empty();
        }
        return carts.findById(owner.guestCartId()).filter(Cart::isGuest);
    }
}
