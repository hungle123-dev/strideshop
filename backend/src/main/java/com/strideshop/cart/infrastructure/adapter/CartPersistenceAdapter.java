package com.strideshop.cart.infrastructure.adapter;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.strideshop.cart.application.port.driven.CartRepositoryPort;
import com.strideshop.cart.domain.model.Cart;
import com.strideshop.cart.domain.model.CartLine;
import com.strideshop.cart.infrastructure.persistence.entity.CartJpaEntity;
import com.strideshop.cart.infrastructure.persistence.entity.CartLineJpaEmbeddable;
import com.strideshop.cart.infrastructure.persistence.repository.CartJpaRepository;

import lombok.RequiredArgsConstructor;

/** Lưu và dựng lại {@link Cart} (TD-06): tự map entity ↔ domain, không class mapper. */
@Component
@RequiredArgsConstructor
public class CartPersistenceAdapter implements CartRepositoryPort {

    private final CartJpaRepository carts;

    @Override
    @Transactional
    public Cart save(Cart cart) {
        CartJpaEntity entity = carts.findById(cart.getId()).orElseGet(CartJpaEntity::new);
        entity.setId(cart.getId());
        entity.setCustomerId(cart.getCustomerId());
        entity.setUpdatedAt(cart.getUpdatedAt());
        syncLines(cart.getLines(), entity.getLines());
        return toDomain(carts.save(entity));
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<Cart> findById(UUID id) {
        return carts.findById(id).map(this::toDomain);
    }

    /**
     * Đồng bộ theo vị trí: dòng giống hệt thì để nguyên, khác thì ghi đè tại chỗ (UPDATE), thừa ở
     * cuối thì xóa, thiếu thì thêm. Không {@code clear()} rồi thêm lại (docs/15 §4.4).
     */
    private void syncLines(List<CartLine> wanted, List<CartLineJpaEmbeddable> rows) {
        for (int i = 0; i < wanted.size(); i++) {
            CartLine line = wanted.get(i);
            CartLineJpaEmbeddable row = new CartLineJpaEmbeddable(line.skuId(), line.quantity());
            if (i >= rows.size()) {
                rows.add(row);
            } else if (!rows.get(i).equals(row)) {
                rows.set(i, row);
            }
        }
        while (rows.size() > wanted.size()) {
            rows.removeLast();
        }
    }

    private Cart toDomain(CartJpaEntity entity) {
        return Cart.builder()
                .id(entity.getId())
                .customerId(entity.getCustomerId())
                .updatedAt(entity.getUpdatedAt())
                .lines(
                        entity.getLines().stream()
                                .map(row -> new CartLine(row.getSkuId(), row.getQuantity()))
                                .toList())
                .build();
    }
}
