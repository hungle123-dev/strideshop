package com.strideshop.cart.application.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.strideshop.cart.application.dto.WishlistItemCommand;
import com.strideshop.cart.application.port.driven.WishlistRepositoryPort;
import com.strideshop.cart.application.port.driving.RemoveWishlistItemUseCase;
import com.strideshop.cart.domain.model.Wishlist;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class RemoveWishlistItemService implements RemoveWishlistItemUseCase {

    private final WishlistRepositoryPort lists;

    @Override
    @Transactional
    public void execute(WishlistItemCommand command) {
        Wishlist list = lists.load(command.accountId());
        if (list.remove(command.colorwayCode())) lists.delete(list.getId(), command.colorwayCode());
    }
}
