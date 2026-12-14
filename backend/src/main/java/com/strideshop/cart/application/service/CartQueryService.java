package com.strideshop.cart.application.service;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.strideshop.cart.application.dto.CartItemView;
import com.strideshop.cart.application.dto.CartOwner;
import com.strideshop.cart.application.dto.CartView;
import com.strideshop.cart.application.port.driven.CartRepositoryPort;
import com.strideshop.cart.application.port.driving.CartQueryUseCase;
import com.strideshop.cart.domain.model.Cart;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class CartQueryService implements CartQueryUseCase {

    private final CartRepositoryPort carts;
    private final CartFinder finder;
    private final CartViewAssembler assembler;

    @Override
    @Transactional(readOnly = true)
    public CartView get(CartOwner owner) {
        return finder.find(owner).map(assembler::toView).orElseGet(CartView::empty);
    }

    @Override
    @Transactional(readOnly = true)
    public int count(CartOwner owner) {
        return finder.find(owner).map(Cart::totalQuantity).orElse(0);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<UUID> findId(CartOwner owner) {
        return finder.find(owner).map(Cart::getId);
    }

    @Override
    @Transactional(readOnly = true)
    public List<CartItemView> items(UUID cartId) {
        if (cartId == null) {
            return List.of();
        }
        return carts.findById(cartId)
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
}
