package com.strideshop.cart.application.service;

import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.strideshop.cart.application.dto.WishlistView;
import com.strideshop.cart.application.port.driven.WishlistRepositoryPort;
import com.strideshop.cart.application.port.driving.WishlistQueryUseCase;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class WishlistQueryService implements WishlistQueryUseCase {

    private final WishlistRepositoryPort lists;

    @Override
    @Transactional(readOnly = true)
    public WishlistView get(UUID accountId) {
        return WishlistView.from(lists.load(accountId));
    }
}
