package com.strideshop.cart.application.service;

import java.util.ArrayList;
import java.util.LinkedHashMap;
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
import com.strideshop.inventory.application.dto.StockCheckView;
import com.strideshop.inventory.application.port.driving.CheckStockUseCase;

import lombok.RequiredArgsConstructor;

/**
 * Ghép giỏ với thông tin hiện tại của catalog (D-6) và mức tồn kho (FR-CART-05): một lần gọi {@link
 * SkuSummaryQueryUseCase} và một lần {@link CheckStockUseCase} cho cả giỏ. Dùng chung cho mọi use
 * case trả {@link CartView}, nên khách sửa số lượng xong thấy ngay dòng đó đã đủ hàng chưa.
 */
@Component
@RequiredArgsConstructor
class CartViewAssembler {

    private final SkuSummaryQueryUseCase skuSummaries;
    private final CheckStockUseCase stock;

    CartView toView(Cart cart) {
        return toView(
                cart,
                skuSummaries.findPublished(cart.getLines().stream().map(CartLine::skuId).toList()));
    }

    /** Khi bên gọi đã hỏi catalog rồi: {@code skus} phải gồm mọi SKU đang bán của giỏ. */
    CartView toView(Cart cart, Map<UUID, SkuSummaryView> skus) {
        List<CartLine> lines = cart.getLines();
        Map<UUID, StockCheckView> coverage = stock.coverageOf(stillSold(lines, skus));

        List<CartLineView> views = new ArrayList<>(lines.size());
        MoneyView subtotal = null;
        for (CartLine line : lines) {
            SkuSummaryView sku = skus.get(line.skuId());
            if (sku == null) {
                views.add(CartLineView.unavailable(line.skuId(), line.quantity()));
                continue;
            }
            CartLineView view = CartLineView.of(sku, line.quantity(), coverage.get(line.skuId()));
            views.add(view);
            subtotal =
                    subtotal == null
                            ? view.lineTotal()
                            : new MoneyView(
                                    Math.addExact(subtotal.amount(), view.lineTotal().amount()),
                                    subtotal.currency());
        }
        CartView.RestoredView restored =
                cart.getRestoredFrom() == null
                        ? null
                        : new CartView.RestoredView(
                                cart.getRestoredFrom(), cart.isRestoredCapped());
        return new CartView(cart.getId(), views, cart.totalQuantity(), subtotal, restored);
    }

    /** Số lượng theo SKU của các dòng còn bán; dòng đã gỡ không cần hỏi kho. */
    private static Map<UUID, Integer> stillSold(
            List<CartLine> lines, Map<UUID, SkuSummaryView> skus) {
        Map<UUID, Integer> quantities = new LinkedHashMap<>();
        for (CartLine line : lines) {
            if (skus.containsKey(line.skuId())) {
                quantities.put(line.skuId(), line.quantity());
            }
        }
        return quantities;
    }
}
