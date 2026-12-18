package com.strideshop.cart.application.service;

import java.time.Clock;
import java.time.Instant;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.strideshop.cart.application.dto.AddCartItemCommand;
import com.strideshop.cart.application.dto.CartOwner;
import com.strideshop.cart.application.dto.CartView;
import com.strideshop.cart.application.port.driven.CartRepositoryPort;
import com.strideshop.cart.application.port.driving.AddCartItemUseCase;
import com.strideshop.cart.domain.exception.SkuNotFoundException;
import com.strideshop.cart.domain.exception.SkuOutOfStockException;
import com.strideshop.cart.domain.model.Cart;
import com.strideshop.catalog.application.dto.SkuSummaryView;
import com.strideshop.catalog.application.port.driving.SkuSummaryQueryUseCase;
import com.strideshop.inventory.application.dto.Availability;
import com.strideshop.inventory.application.port.driving.GetAvailabilityUseCase;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Thêm SKU vào giỏ (FR-CART-01, BD-06): cộng dồn nếu đã có, vượt 5 thì 409 và giỏ giữ nguyên. Khách
 * chưa có giỏ (hoặc cookie trỏ tới giỏ đã mất) thì tạo giỏ mới ở lần thêm này (BD-07). Không giữ
 * hàng ở giỏ (BD-01), nhưng SKU đang hết hàng thì từ chối ngay (FR-CAT-05) thay vì để khách tới
 * bước thanh toán mới biết.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AddCartItemService implements AddCartItemUseCase {

    private final CartRepositoryPort carts;
    private final CartFinder finder;
    private final SkuSummaryQueryUseCase skuSummaries;
    private final GetAvailabilityUseCase availability;
    private final CartViewAssembler assembler;
    private final Clock clock;

    @Override
    @Transactional
    public CartView execute(AddCartItemCommand command) {
        Instant now = Instant.now(clock);
        CartOwner owner = command.owner();
        Cart cart = finder.find(owner).orElse(null);
        boolean created = cart == null;
        if (created) {
            cart =
                    owner.isSignedIn()
                            ? Cart.forCustomer(owner.customerId(), now)
                            : Cart.forGuest(now);
        }
        // Hỏi catalog một lần cho cả món mới lẫn các món đang có, dùng lại khi dựng response.
        Map<UUID, SkuSummaryView> skus = skuSummaries.findPublished(skusOf(cart, command.skuId()));
        if (!skus.containsKey(command.skuId())) {
            throw new SkuNotFoundException(command.skuId());
        }
        if (availability.levelsOf(List.of(command.skuId())).get(command.skuId())
                == Availability.OUT) {
            throw new SkuOutOfStockException(command.skuId());
        }
        cart.addItem(command.skuId(), command.quantity(), now);
        Cart saved = carts.save(cart);
        if (created) {
            log.info("cart.created id={}", saved.getId());
        }
        return assembler.toView(saved, skus);
    }

    private static Set<UUID> skusOf(Cart cart, UUID added) {
        Set<UUID> skus = new LinkedHashSet<>();
        cart.getLines().forEach(line -> skus.add(line.skuId()));
        skus.add(added);
        return skus;
    }
}
