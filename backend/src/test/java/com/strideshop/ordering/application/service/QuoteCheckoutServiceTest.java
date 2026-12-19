package com.strideshop.ordering.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import com.strideshop.cart.application.dto.CartContentsView;
import com.strideshop.cart.application.dto.CartItemView;
import com.strideshop.cart.application.port.driving.CartQueryUseCase;
import com.strideshop.catalog.application.dto.SkuSummaryView;
import com.strideshop.catalog.application.port.driving.SkuSummaryQueryUseCase;
import com.strideshop.common.application.dto.MoneyView;
import com.strideshop.inventory.application.port.driving.CheckStockUseCase;
import com.strideshop.ordering.application.dto.CheckoutLineView;
import com.strideshop.ordering.application.dto.CheckoutQuoteView;
import com.strideshop.ordering.application.dto.QuoteCheckoutCommand;
import com.strideshop.ordering.domain.exception.CartEmptyException;
import com.strideshop.ordering.domain.exception.CartItemUnavailableException;
import com.strideshop.ordering.domain.model.ShippingMethod;
import com.strideshop.pricing.application.dto.PriceQuoteView;
import com.strideshop.pricing.application.dto.QuotePriceCommand;
import com.strideshop.pricing.application.port.driving.QuotePriceUseCase;

class QuoteCheckoutServiceTest {

    private static final UUID CART = UUID.randomUUID();
    private static final long CART_VERSION = 4;
    private static final UUID SALE_SKU = UUID.randomUUID();
    private static final UUID PLAIN_SKU = UUID.randomUUID();
    private static final UUID CATEGORY = UUID.randomUUID();

    private CartQueryUseCase cartQuery;
    private SkuSummaryQueryUseCase skus;
    private QuotePriceUseCase pricing;
    private CheckStockUseCase stock;
    private QuoteCheckoutService service;

    @BeforeEach
    void setUp() {
        cartQuery = mock(CartQueryUseCase.class);
        skus = mock(SkuSummaryQueryUseCase.class);
        pricing = mock(QuotePriceUseCase.class);
        stock = mock(CheckStockUseCase.class);
        service = new QuoteCheckoutService(cartQuery, skus, pricing, stock);
        when(pricing.quote(any()))
                .thenReturn(new PriceQuoteView(vnd(5_000_000), vnd(0), vnd(0), vnd(5_000_000)));
    }

    @Test
    void emptyOrMissingCart_isCartEmpty() {
        when(cartQuery.contents(any())).thenReturn(CartContentsView.empty());

        assertThatThrownBy(() -> service.quote(command(null)))
                .isInstanceOf(CartEmptyException.class)
                .hasFieldOrPropertyWithValue("code", "CART_EMPTY");
        verifyNoInteractions(skus, pricing);
    }

    @Test
    void withdrawnProducts_areListedAndNothingIsPriced() {
        UUID gone1 = UUID.randomUUID();
        UUID gone2 = UUID.randomUUID();
        when(cartQuery.contents(CART))
                .thenReturn(
                        contents(
                                List.of(
                                        new CartItemView(gone1, 1),
                                        new CartItemView(PLAIN_SKU, 1),
                                        new CartItemView(gone2, 2))));
        when(skus.findPublished(anyCollection()))
                .thenReturn(Map.of(PLAIN_SKU, sku(PLAIN_SKU, 1_000_000, null, false)));

        assertThatThrownBy(() -> service.quote(command(CART)))
                .isInstanceOf(CartItemUnavailableException.class)
                .hasFieldOrPropertyWithValue("code", "CART_ITEM_UNAVAILABLE")
                .hasFieldOrPropertyWithValue("skuIds", List.of(gone1, gone2));
        verifyNoInteractions(pricing);
    }

    @Test
    void quote_usesCurrentSalePrice_keepsCartOrder_andReturnsServerTotals() {
        when(cartQuery.contents(CART))
                .thenReturn(
                        contents(
                                List.of(
                                        new CartItemView(SALE_SKU, 2),
                                        new CartItemView(PLAIN_SKU, 1))));
        when(skus.findPublished(List.of(SALE_SKU, PLAIN_SKU)))
                .thenReturn(
                        Map.of(
                                SALE_SKU, sku(SALE_SKU, 2_500_000, 2_000_000L, true),
                                PLAIN_SKU, sku(PLAIN_SKU, 1_000_000, null, false)));

        CheckoutQuoteView quote = service.quote(command(CART));

        assertThat(quote.lines())
                .extracting(
                        CheckoutLineView::skuId,
                        CheckoutLineView::unitPrice,
                        CheckoutLineView::quantity,
                        CheckoutLineView::lineTotal)
                .containsExactly(
                        tuple(SALE_SKU, vnd(2_000_000), 2, vnd(4_000_000)),
                        tuple(PLAIN_SKU, vnd(1_000_000), 1, vnd(1_000_000)));
        assertThat(quote.lines().getFirst().productName()).isEqualTo("Evo Runner");
        assertThat(quote.shippingMethod()).isEqualTo(ShippingMethod.STANDARD);
        assertThat(quote.total()).isEqualTo(vnd(5_000_000));
        // ORD-11: the order will carry the version these lines were read at.
        assertThat(quote.cartVersion()).isEqualTo(CART_VERSION);

        ArgumentCaptor<QuotePriceCommand> sent = ArgumentCaptor.forClass(QuotePriceCommand.class);
        verify(pricing).quote(sent.capture());
        assertThat(sent.getValue().member()).isFalse();
        assertThat(sent.getValue().lines())
                .containsExactly(
                        new QuotePriceCommand.Line(SALE_SKU, CATEGORY, vnd(2_000_000), 2, true),
                        new QuotePriceCommand.Line(PLAIN_SKU, CATEGORY, vnd(1_000_000), 1, false));
    }

    private static CartContentsView contents(List<CartItemView> items) {
        return new CartContentsView(CART_VERSION, items);
    }

    /** FR-CHK-10: the free delivery itself is pricing's rule (ShippingRule). */
    /**
     * REV-08: not enough stock stops the very first summary with the same INSUFFICIENT_STOCK as
     * placing the order, instead of after the customer filled in three steps.
     */
    @Test
    void notEnoughStock_stopsTheQuote_beforePricing() {
        when(cartQuery.contents(CART))
                .thenReturn(
                        contents(
                                List.of(
                                        new CartItemView(SALE_SKU, 2),
                                        new CartItemView(PLAIN_SKU, 1))));
        when(skus.findPublished(anyCollection()))
                .thenReturn(
                        Map.of(
                                SALE_SKU, sku(SALE_SKU, 2_500_000, 2_000_000L, true),
                                PLAIN_SKU, sku(PLAIN_SKU, 1_000_000, null, false)));
        IllegalStateException shortage = new IllegalStateException("INSUFFICIENT_STOCK");
        doThrow(shortage).when(stock).requireOrderable(Map.of(SALE_SKU, 2, PLAIN_SKU, 1));

        assertThatThrownBy(() -> service.quote(command(CART))).isSameAs(shortage);
        verifyNoInteractions(pricing);
    }

    @Test
    void signedInCustomer_isPricedAsAMember() {
        when(cartQuery.contents(CART))
                .thenReturn(contents(List.of(new CartItemView(PLAIN_SKU, 1))));
        when(skus.findPublished(List.of(PLAIN_SKU)))
                .thenReturn(Map.of(PLAIN_SKU, sku(PLAIN_SKU, 1_000_000, null, false)));

        service.quote(new QuoteCheckoutCommand(UUID.randomUUID(), CART, ShippingMethod.STANDARD));

        ArgumentCaptor<QuotePriceCommand> sent = ArgumentCaptor.forClass(QuotePriceCommand.class);
        verify(pricing).quote(sent.capture());
        assertThat(sent.getValue().member()).isTrue();
    }

    private static QuoteCheckoutCommand command(UUID cartId) {
        return new QuoteCheckoutCommand(null, cartId, ShippingMethod.STANDARD);
    }

    private static SkuSummaryView sku(
            UUID id, long listPrice, Long salePrice, boolean promotionExcluded) {
        return SkuSummaryView.builder()
                .skuId(id)
                .productSlug("evo-runner")
                .productName("Evo Runner")
                .colorwayCode("EVO1")
                .colorName("Midnight Black")
                .sizeLabel("42")
                .imageUrl("https://cdn.example/EVO1/1.webp")
                .listPrice(vnd(listPrice))
                .salePrice(salePrice == null ? null : vnd(salePrice))
                .categoryId(CATEGORY)
                .promotionExcluded(promotionExcluded)
                .build();
    }

    private static MoneyView vnd(long amount) {
        return new MoneyView(amount, "VND");
    }
}
