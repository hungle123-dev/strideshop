package com.strideshop.cart.application.service;

import java.time.Clock;
import java.time.Instant;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.strideshop.cart.application.dto.WishlistItemCommand;
import com.strideshop.cart.application.port.driven.WishlistRepositoryPort;
import com.strideshop.cart.application.port.driving.AddWishlistItemUseCase;
import com.strideshop.cart.domain.model.Wishlist;
import com.strideshop.catalog.application.port.driving.ProductQueryUseCase;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class AddWishlistItemService implements AddWishlistItemUseCase {

    private final WishlistRepositoryPort lists;
    private final ProductQueryUseCase catalog;
    private final Clock clock;

    @Override
    @Transactional
    public void execute(WishlistItemCommand command) {
        Wishlist list = lists.load(command.accountId());
        List<String> added = list.merge(List.of(command.colorwayCode()));
        if (added.isEmpty()) return;
        catalog.getByColorwayCode(command.colorwayCode());
        lists.insert(list.getId(), added, Instant.now(clock));
    }
}
