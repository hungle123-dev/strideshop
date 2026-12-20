package com.strideshop.cart.application.port.driven;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import com.strideshop.cart.domain.model.Wishlist;

public interface WishlistRepositoryPort {
    Wishlist load(UUID accountId);

    void insert(UUID accountId, List<String> codes, Instant now);

    void delete(UUID accountId, String code);
}
