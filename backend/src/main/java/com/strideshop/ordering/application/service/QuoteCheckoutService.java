package com.strideshop.ordering.application.service;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.strideshop.cart.application.dto.CartItemView;
import com.strideshop.cart.application.port.driving.CartQueryUseCase;
import com.strideshop.catalog.application.dto.SkuSummaryView;
import com.strideshop.catalog.application.port.driving.SkuSummaryQueryUseCase;
import com.strideshop.common.application.dto.MoneyView;
import com.strideshop.ordering.application.dto.CheckoutLineView;
import com.strideshop.ordering.application.dto.CheckoutQuoteView;
import com.strideshop.ordering.application.dto.QuoteCheckoutCommand;
import com.strideshop.ordering.application.port.driving.QuoteCheckoutUseCase;
import com.strideshop.ordering.domain.exception.CartEmptyException;
import com.strideshop.ordering.domain.exception.CartItemUnavailableException;
import com.strideshop.pricing.application.dto.PriceQuoteView;
import com.strideshop.pricing.application.dto.QuotePriceCommand;
import com.strideshop.pricing.application.port.driving.QuotePriceUseCase;

import lombok.RequiredArgsConstructor;

/**
 * Tính tiền checkout ở server (FR-CHK-09): dòng giỏ từ {@code cart}, giá hiện tại từ {@code
 * catalog}, tổng và phí giao hàng từ {@code pricing}. Client không gửi giá nào. Chưa có mã giảm giá
 * và chưa có member (M3 plan D-9, D-5).
 */
@Service
@RequiredArgsConstructor
public class QuoteCheckoutService implements QuoteCheckoutUseCase {

    private final CartQueryUseCase cartQuery;
    private final SkuSummaryQueryUseCase skuSummaries;
    private final QuotePriceUseCase pricing;

    @Override
    @Transactional(readOnly = true)
    public CheckoutQuoteView quote(QuoteCheckoutCommand command) {
        List<CartItemView> items = cartQuery.items(command.cartId());
        if (items.isEmpty()) {
            throw new CartEmptyException();
        }
        Map<UUID, SkuSummaryView> skus =
                skuSummaries.findPublished(items.stream().map(CartItemView::skuId).toList());
        List<UUID> unavailable =
                items.stream()
                        .map(CartItemView::skuId)
                        .filter(id -> !skus.containsKey(id))
                        .toList();
        if (!unavailable.isEmpty()) {
            throw new CartItemUnavailableException(unavailable);
        }

        List<CheckoutLineView> lines =
                items.stream()
                        .map(item -> toLine(skus.get(item.skuId()), item.quantity()))
                        .toList();
        PriceQuoteView price =
                pricing.quote(
                        new QuotePriceCommand(
                                items.stream()
                                        .map(item -> toPriced(skus.get(item.skuId()), item))
                                        .toList(),
                                false));
        return new CheckoutQuoteView(
                lines,
                command.shippingMethod(),
                price.subtotal(),
                price.discount(),
                price.shippingFee(),
                price.total());
    }

    private static MoneyView effectivePrice(SkuSummaryView sku) {
        return sku.salePrice() != null ? sku.salePrice() : sku.listPrice();
    }

    private static CheckoutLineView toLine(SkuSummaryView sku, int quantity) {
        MoneyView unit = effectivePrice(sku);
        return CheckoutLineView.builder()
                .skuId(sku.skuId())
                .productName(sku.productName())
                .colorName(sku.colorName())
                .sizeLabel(sku.sizeLabel())
                .imageUrl(sku.imageUrl())
                .unitPrice(unit)
                .quantity(quantity)
                .lineTotal(
                        new MoneyView(Math.multiplyExact(unit.amount(), quantity), unit.currency()))
                .build();
    }

    private static QuotePriceCommand.Line toPriced(SkuSummaryView sku, CartItemView item) {
        return new QuotePriceCommand.Line(
                sku.skuId(),
                sku.categoryId(),
                effectivePrice(sku),
                item.quantity(),
                sku.promotionExcluded());
    }
}
