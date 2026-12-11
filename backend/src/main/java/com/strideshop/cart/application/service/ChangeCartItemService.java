package com.strideshop.cart.application.service;

import java.time.Clock;
import java.time.Instant;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.strideshop.cart.application.dto.CartView;
import com.strideshop.cart.application.dto.ChangeCartItemCommand;
import com.strideshop.cart.application.port.driven.CartRepositoryPort;
import com.strideshop.cart.application.port.driving.ChangeCartItemUseCase;
import com.strideshop.cart.domain.exception.CartItemNotFoundException;
import com.strideshop.cart.domain.model.Cart;

import lombok.RequiredArgsConstructor;

/** Đặt lại số lượng một dòng (FR-CART-08); dòng hoặc giỏ không có → 404 CART_ITEM_NOT_FOUND. */
@Service
@RequiredArgsConstructor
public class ChangeCartItemService implements ChangeCartItemUseCase {

    private final CartRepositoryPort carts;
    private final CartViewAssembler assembler;
    private final Clock clock;

    @Override
    @Transactional
    public CartView execute(ChangeCartItemCommand command) {
        Cart cart =
                (command.cartId() == null ? null : carts.findById(command.cartId()).orElse(null));
        if (cart == null) {
            throw new CartItemNotFoundException(command.skuId());
        }
        cart.changeQuantity(command.skuId(), command.quantity(), Instant.now(clock));
        return assembler.toView(carts.save(cart));
    }
}
