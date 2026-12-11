package com.strideshop.cart.application.service;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.strideshop.cart.application.dto.CartItemView;
import com.strideshop.cart.application.dto.CartView;
import com.strideshop.cart.application.port.driven.CartRepositoryPort;
import com.strideshop.cart.application.port.driving.CartQueryUseCase;
import com.strideshop.cart.domain.model.Cart;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class CartQueryService implements CartQueryUseCase {

    private final CartRepositoryPort carts;
    private final CartViewAssembler assembler;

    @Override
    @Transactional(readOnly = true)
    public CartView get(UUID cartId) {
        return find(cartId).map(assembler::toView).orElseGet(CartView::empty);
    }

    @Override
    @Transactional(readOnly = true)
    public int count(UUID cartId) {
        return find(cartId).map(Cart::totalQuantity).orElse(0);
    }

    @Override
    @Transactional(readOnly = true)
    public List<CartItemView> items(UUID cartId) {
        return find(cartId)
                .map(
                        cart ->
                                cart.getLines().stream()
                                        .map(
                                                line ->
                                                        new CartItemView(
                                                                line.skuId(), line.quantity()))
                                        .toList())
                .orElse(List.of());
    }

    private Optional<Cart> find(UUID cartId) {
        return cartId == null ? Optional.empty() : carts.findById(cartId);
    }
}
