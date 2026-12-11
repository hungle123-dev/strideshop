package com.strideshop.cart.application.service;

import java.time.Clock;
import java.time.Instant;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.strideshop.cart.application.dto.CartView;
import com.strideshop.cart.application.dto.RemoveCartItemCommand;
import com.strideshop.cart.application.port.driven.CartRepositoryPort;
import com.strideshop.cart.application.port.driving.RemoveCartItemUseCase;
import com.strideshop.cart.domain.exception.CartItemNotFoundException;
import com.strideshop.cart.domain.model.Cart;

import lombok.RequiredArgsConstructor;

/**
 * Xóa một dòng (FR-CART-08). Domain bỏ qua SKU không có trong giỏ; API thì báo 404 để client biết
 * đang nhìn giỏ cũ (DISC-01).
 */
@Service
@RequiredArgsConstructor
public class RemoveCartItemService implements RemoveCartItemUseCase {

    private final CartRepositoryPort carts;
    private final CartViewAssembler assembler;
    private final Clock clock;

    @Override
    @Transactional
    public CartView execute(RemoveCartItemCommand command) {
        Cart cart =
                (command.cartId() == null ? null : carts.findById(command.cartId()).orElse(null));
        if (cart == null || !cart.removeItem(command.skuId(), Instant.now(clock))) {
            throw new CartItemNotFoundException(command.skuId());
        }
        return assembler.toView(carts.save(cart));
    }
}
