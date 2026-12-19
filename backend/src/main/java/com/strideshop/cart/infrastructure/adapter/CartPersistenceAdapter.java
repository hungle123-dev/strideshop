package com.strideshop.cart.infrastructure.adapter;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.strideshop.cart.application.dto.CartContentsView;
import com.strideshop.cart.application.dto.CartItemView;
import com.strideshop.cart.application.port.driven.CartRepositoryPort;
import com.strideshop.cart.domain.model.Cart;
import com.strideshop.cart.domain.model.CartLine;
import com.strideshop.cart.infrastructure.persistence.entity.CartJpaEntity;
import com.strideshop.cart.infrastructure.persistence.entity.CartLineJpaEmbeddable;
import com.strideshop.cart.infrastructure.persistence.repository.CartJpaRepository;
import com.strideshop.common.jpa.ConstraintViolations;

import lombok.RequiredArgsConstructor;

/** Lưu và dựng lại {@link Cart} (TD-06): tự map entity ↔ domain, không class mapper. */
@Component
@RequiredArgsConstructor
public class CartPersistenceAdapter implements CartRepositoryPort {

    private static final String ONE_PER_CUSTOMER = "uk_cart_customer";

    private final CartJpaRepository carts;

    @Override
    @Transactional
    public Cart save(Cart cart) {
        CartJpaEntity entity = carts.findById(cart.getId()).orElseGet(CartJpaEntity::new);
        entity.setId(cart.getId());
        entity.setCustomerId(cart.getCustomerId());
        entity.setUpdatedAt(cart.getUpdatedAt());
        entity.setRestoredFrom(cart.getRestoredFrom());
        entity.setRestoredCapped(cart.isRestoredCapped());
        syncLines(cart.getLines(), entity.getLines());
        try {
            // Flush ngay để lỗi trùng khóa hiện ra ở đây chứ không phải lúc commit.
            return toDomain(carts.saveAndFlush(entity));
        } catch (DataIntegrityViolationException e) {
            if (ConstraintViolations.isViolationOf(e, ONE_PER_CUSTOMER)) {
                // Khách vừa có giỏ ở request khác: cùng nghĩa với "đã đổi từ lúc đọc".
                throw new OptimisticLockingFailureException("Customer already has a cart", e);
            }
            throw e;
        }
    }

    /**
     * Xóa theo {@code version} đã đọc: giỏ vừa được thêm hàng ở tab khác thì báo lỗi, không mất.
     *
     * <p>Khóa dòng {@code cart} trước. Hibernate xóa {@code cart_line} rồi mới tới {@code cart},
     * ngược với lúc thêm hàng, nên không khóa trước thì hai bên chờ chéo nhau (deadlock).
     */
    @Override
    @Transactional
    public void delete(Cart cart) {
        carts.lockRow(cart.getId());
        carts.findById(cart.getId()).ifPresent(carts::delete);
        carts.flush();
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<Cart> findById(UUID id) {
        return carts.findById(id).map(this::toDomain);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<Cart> findByCustomerId(UUID customerId) {
        return carts.findByCustomerId(customerId).map(this::toDomain);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<CartContentsView> findContents(UUID id) {
        return carts.findWithLinesById(id)
                .map(
                        entity ->
                                new CartContentsView(
                                        entity.getVersion(),
                                        entity.getLines().stream()
                                                .map(
                                                        row ->
                                                                new CartItemView(
                                                                        row.getSkuId(),
                                                                        row.getQuantity()))
                                                .toList()));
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
                .restoredFrom(entity.getRestoredFrom())
                .restoredCapped(entity.isRestoredCapped())
                .lines(
                        entity.getLines().stream()
                                .map(row -> new CartLine(row.getSkuId(), row.getQuantity()))
                                .toList())
                .build();
    }
}
