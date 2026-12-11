package com.strideshop.cart.application.port.driven;

import java.util.Optional;
import java.util.UUID;

import com.strideshop.cart.domain.model.Cart;

public interface CartRepositoryPort {

    /** Thêm mới hoặc ghi đè; bị đổi đồng thời ở chỗ khác thì báo lỗi optimistic lock. */
    Cart save(Cart cart);

    Optional<Cart> findById(UUID id);
}
