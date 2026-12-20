package com.strideshop.cart.application.port.driving;

import java.util.UUID;

import com.strideshop.cart.application.dto.WishlistView;

public interface WishlistQueryUseCase {
    WishlistView get(UUID accountId);
}
