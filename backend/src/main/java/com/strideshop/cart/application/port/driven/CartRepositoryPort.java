package com.strideshop.cart.application.port.driven;

import java.util.Optional;
import java.util.UUID;

import com.strideshop.cart.application.dto.CartContentsView;
import com.strideshop.cart.domain.model.Cart;

/**
 * Mọi thao tác ghi bị chỗ khác ghi trước thì báo {@code OptimisticLockingFailureException}: giỏ đã
 * đổi từ lúc đọc, hoặc khách vừa có giỏ khác (mỗi tài khoản một giỏ).
 */
public interface CartRepositoryPort {

    /** Thêm mới hoặc ghi đè. */
    Cart save(Cart cart);

    void delete(Cart cart);

    Optional<Cart> findById(UUID id);

    Optional<Cart> findByCustomerId(UUID customerId);

    /** Dòng giỏ và phiên bản giỏ đọc cùng một lúc (một câu SQL), cho checkout (ORD-11). */
    Optional<CartContentsView> findContents(UUID id);
}
