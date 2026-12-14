package com.strideshop.cart.application.service;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.springframework.stereotype.Component;

import com.strideshop.cart.application.dto.CartLineView;
import com.strideshop.cart.application.dto.CartView;
import com.strideshop.cart.domain.model.Cart;
import com.strideshop.cart.domain.model.CartLine;
import com.strideshop.catalog.application.dto.SkuSummaryView;
import com.strideshop.catalog.application.port.driving.SkuSummaryQueryUseCase;
import com.strideshop.common.application.dto.MoneyView;

import lombok.RequiredArgsConstructor;

/**
 * Ghép giỏ với thông tin hiện tại của catalog (D-6): một lần gọi {@link SkuSummaryQueryUseCase} cho
 * cả giỏ. Dùng chung cho mọi use case trả {@link CartView}.
 */
@Component
@RequiredArgsConstructor
class CartViewAssembler {

    private final SkuSummaryQueryUseCase skuSummaries;

    CartView toView(Cart cart) {
        return toView(
                cart,
                skuSummaries.findPublished(cart.getLines().stream().map(CartLine::skuId).toList()));
    }

    /** Khi bên gọi đã hỏi catalog rồi: {@code skus} phải gồm mọi SKU đang bán của giỏ. */
    CartView toView(Cart cart, Map<UUID, SkuSummaryView> skus) {
        List<CartLine> lines = cart.getLines();

        List<CartLineView> views = new ArrayList<>(lines.size());
        MoneyView subtotal = null;
        for (CartLine line : lines) {
            SkuSummaryView sku = skus.get(line.skuId());
            if (sku == null) {
                views.add(CartLineView.unavailable(line.skuId(), line.quantity()));
                continue;
            }
            CartLineView view = CartLineView.of(sku, line.quantity());
            views.add(view);
            subtotal =
                    subtotal == null
                            ? view.lineTotal()
                            : new MoneyView(
                                    Math.addExact(subtotal.amount(), view.lineTotal().amount()),
                                    subtotal.currency());
        }
        return new CartView(cart.getId(), views, cart.totalQuantity(), subtotal);
    }
}
