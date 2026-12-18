package com.strideshop.cart.application.service;

import java.time.Clock;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;

import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.strideshop.cart.application.port.driven.CartRepositoryPort;
import com.strideshop.cart.application.port.driving.RemovePurchasedItemsUseCase;
import com.strideshop.cart.domain.model.Cart;

import lombok.RequiredArgsConstructor;

/**
 * Hai lớp kiểm, cùng một cơ chế là phiên bản của giỏ:
 *
 * <ol>
 *   <li>Phiên bản đọc được bây giờ phải là phiên bản lúc báo giá: đọc trong cùng transaction nên
 *       đây là phiên bản transaction này đã thấy.
 *   <li>{@code @Version} khi ghi: transaction khác commit giữa lúc đọc và lúc ghi thì {@code UPDATE
 *       … WHERE version = …} không trúng dòng nào, lần ghi này hỏng.
 * </ol>
 *
 * Hai tab cùng đặt một giỏ: tab tới sau đứng chờ dòng giỏ, rồi hỏng ở lớp 2.
 */
@Service
@RequiredArgsConstructor
public class RemovePurchasedItemsService implements RemovePurchasedItemsUseCase {

    private final CartRepositoryPort carts;
    private final Clock clock;

    @Override
    @Transactional
    public void remove(UUID cartId, long quotedVersion, Map<UUID, Integer> purchased) {
        Long current = carts.findContents(cartId).map(contents -> contents.version()).orElse(null);
        if (current == null || current != quotedVersion) {
            throw new OptimisticLockingFailureException(
                    "Cart " + cartId + " is at version " + current + ", not " + quotedVersion);
        }
        Cart cart = carts.findById(cartId).orElseThrow();
        Instant now = Instant.now(clock);
        purchased.forEach((skuId, quantity) -> cart.takeOut(skuId, quantity, now));
        carts.save(cart);
    }
}
