package com.strideshop.cart.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.strideshop.cart.application.dto.AddCartItemCommand;
import com.strideshop.cart.application.dto.CartItemView;
import com.strideshop.cart.application.dto.CartLineView;
import com.strideshop.cart.application.dto.CartView;
import com.strideshop.cart.application.dto.ChangeCartItemCommand;
import com.strideshop.cart.application.dto.RemoveCartItemCommand;
import com.strideshop.cart.application.port.driven.CartRepositoryPort;
import com.strideshop.cart.domain.exception.CartItemNotFoundException;
import com.strideshop.cart.domain.exception.CartLineLimitExceededException;
import com.strideshop.cart.domain.exception.SkuNotFoundException;
import com.strideshop.cart.domain.exception.SkuOutOfStockException;
import com.strideshop.cart.domain.model.Cart;
import com.strideshop.catalog.application.dto.SkuSummaryView;
import com.strideshop.catalog.application.port.driving.SkuSummaryQueryUseCase;
import com.strideshop.common.application.dto.MoneyView;
import com.strideshop.inventory.application.port.driving.GetAvailabilityUseCase;

/** CART-01 use cases with mocked ports: guest cart lifecycle, BD-06..08. */
class CartServicesTest {

    private static final Instant NOW = Instant.parse("2026-12-11T00:00:00Z");
    private static final Clock CLOCK = Clock.fixed(NOW, ZoneOffset.UTC);
    private static final UUID SALE_SKU = UUID.randomUUID();
    private static final UUID PLAIN_SKU = UUID.randomUUID();

    private CartRepositoryPort carts;
    private SkuSummaryQueryUseCase skus;
    private GetAvailabilityUseCase availability;
    private AddCartItemService add;
    private ChangeCartItemService change;
    private RemoveCartItemService remove;
    private CartQueryService query;

    @BeforeEach
    void setUp() {
        carts = mock(CartRepositoryPort.class);
        skus = mock(SkuSummaryQueryUseCase.class);
        availability = mock(GetAvailabilityUseCase.class);
        when(availability.levelsOf(anyCollection()))
                .thenAnswer(
                        invocation -> {
                            Collection<UUID> ids = invocation.getArgument(0);
                            return ids.stream()
                                    .collect(Collectors.toMap(id -> id, id -> "IN_STOCK"));
                        });
        when(carts.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
        when(skus.findPublished(anyCollection()))
                .thenAnswer(
                        invocation -> {
                            Collection<UUID> ids = invocation.getArgument(0);
                            Map<UUID, SkuSummaryView> all =
                                    Map.of(
                                            SALE_SKU, sku(SALE_SKU, 2_500_000, 2_000_000L),
                                            PLAIN_SKU, sku(PLAIN_SKU, 1_000_000, null));
                            return ids.stream()
                                    .filter(all::containsKey)
                                    .collect(Collectors.toMap(id -> id, all::get));
                        });
        CartViewAssembler assembler = new CartViewAssembler(skus);
        add = new AddCartItemService(carts, skus, availability, assembler, CLOCK);
        change = new ChangeCartItemService(carts, assembler, CLOCK);
        remove = new RemoveCartItemService(carts, assembler, CLOCK);
        query = new CartQueryService(carts, assembler);
    }

    @Test
    void add_withoutCart_createsGuestCart() {
        CartView view = add.execute(new AddCartItemCommand(null, SALE_SKU, 2));

        assertThat(view.id()).isNotNull();
        assertThat(view.totalQuantity()).isEqualTo(2);
        CartLineView line = view.lines().getFirst();
        assertThat(line.available()).isTrue();
        assertThat(line.unitPrice()).isEqualTo(new MoneyView(2_000_000, "VND"));
        assertThat(line.listPrice()).isEqualTo(new MoneyView(2_500_000, "VND"));
        assertThat(line.lineTotal()).isEqualTo(new MoneyView(4_000_000, "VND"));
        assertThat(view.subtotal()).isEqualTo(new MoneyView(4_000_000, "VND"));
    }

    @Test
    void add_sameSku_addsUpQuantity() {
        Cart cart = cartWith(SALE_SKU, 2);

        CartView view = add.execute(new AddCartItemCommand(cart.getId(), SALE_SKU, 3));

        assertThat(view.id()).isEqualTo(cart.getId());
        assertThat(view.lines()).singleElement().extracting(CartLineView::quantity).isEqualTo(5);
    }

    @Test
    void add_toAFilledCart_asksTheCatalogOnce_forEveryLine() {
        Cart cart = cartWith(SALE_SKU, 1);

        CartView view = add.execute(new AddCartItemCommand(cart.getId(), PLAIN_SKU, 1));

        assertThat(view.lines())
                .extracting(CartLineView::skuId, CartLineView::available)
                .containsExactly(tuple(SALE_SKU, true), tuple(PLAIN_SKU, true));
        verify(skus).findPublished(anyCollection());
    }

    @Test
    void add_overLimit_isConflictAndNothingSaved() {
        Cart cart = cartWith(SALE_SKU, 4);

        assertThatThrownBy(() -> add.execute(new AddCartItemCommand(cart.getId(), SALE_SKU, 2)))
                .isInstanceOf(CartLineLimitExceededException.class);
        verify(carts, never()).save(any());
    }

    @Test
    void add_unknownOrUnpublishedSku_isNotFound() {
        assertThatThrownBy(() -> add.execute(new AddCartItemCommand(null, UUID.randomUUID(), 1)))
                .isInstanceOf(SkuNotFoundException.class)
                .hasFieldOrPropertyWithValue("code", "SKU_NOT_FOUND");
        verify(carts, never()).save(any());
    }

    @Test
    void add_outOfStockSku_isConflictAndNothingSaved() {
        when(availability.levelsOf(List.of(PLAIN_SKU))).thenReturn(Map.of(PLAIN_SKU, "OUT"));

        assertThatThrownBy(() -> add.execute(new AddCartItemCommand(null, PLAIN_SKU, 1)))
                .isInstanceOf(SkuOutOfStockException.class)
                .hasFieldOrPropertyWithValue("code", "OUT_OF_STOCK");
        verify(carts, never()).save(any());
    }

    @Test
    void add_cookieForLostCart_startsNewCart() {
        UUID lost = UUID.randomUUID();
        when(carts.findById(lost)).thenReturn(Optional.empty());

        CartView view = add.execute(new AddCartItemCommand(lost, PLAIN_SKU, 1));

        assertThat(view.id()).isNotEqualTo(lost);
    }

    @Test
    void change_setsQuantity() {
        Cart cart = cartWith(PLAIN_SKU, 1);

        CartView view = change.execute(new ChangeCartItemCommand(cart.getId(), PLAIN_SKU, 4));

        assertThat(view.totalQuantity()).isEqualTo(4);
        assertThat(view.subtotal()).isEqualTo(new MoneyView(4_000_000, "VND"));
    }

    @Test
    void change_missingLineOrCart_isNotFound() {
        Cart cart = cartWith(PLAIN_SKU, 1);

        assertThatThrownBy(
                        () -> change.execute(new ChangeCartItemCommand(cart.getId(), SALE_SKU, 2)))
                .isInstanceOf(CartItemNotFoundException.class);
        assertThatThrownBy(() -> change.execute(new ChangeCartItemCommand(null, SALE_SKU, 2)))
                .isInstanceOf(CartItemNotFoundException.class);
    }

    @Test
    void remove_deletesLine() {
        Cart cart = cartWith(PLAIN_SKU, 1);
        cart.addItem(SALE_SKU, 1, NOW);

        CartView view = remove.execute(new RemoveCartItemCommand(cart.getId(), PLAIN_SKU));

        assertThat(view.lines()).extracting(CartLineView::skuId).containsExactly(SALE_SKU);
    }

    @Test
    void remove_missingLineOrCart_isNotFound() {
        Cart cart = cartWith(PLAIN_SKU, 1);

        assertThatThrownBy(() -> remove.execute(new RemoveCartItemCommand(cart.getId(), SALE_SKU)))
                .isInstanceOf(CartItemNotFoundException.class)
                .hasFieldOrPropertyWithValue("code", "CART_ITEM_NOT_FOUND");
        assertThatThrownBy(() -> remove.execute(new RemoveCartItemCommand(null, SALE_SKU)))
                .isInstanceOf(CartItemNotFoundException.class);
        verify(carts, never()).save(any());
    }

    @Test
    void clear_emptiesCart_andIgnoresMissingCart() {
        Cart cart = cartWith(PLAIN_SKU, 2);
        ClearCartService clear = new ClearCartService(carts, CLOCK);

        clear.clear(cart.getId());
        clear.clear(UUID.randomUUID());
        clear.clear(null);

        assertThat(cart.getLines()).isEmpty();
        verify(carts).save(cart);
    }

    @Test
    void query_noCart_isEmpty() {
        UUID lost = UUID.randomUUID();
        when(carts.findById(lost)).thenReturn(Optional.empty());

        assertThat(query.get(null)).isEqualTo(CartView.empty());
        assertThat(query.get(lost)).isEqualTo(CartView.empty());
        assertThat(query.count(null)).isZero();
        assertThat(query.count(lost)).isZero();
        assertThat(query.items(null)).isEmpty();
        assertThat(query.items(lost)).isEmpty();
    }

    @Test
    void query_items_areSkuAndQuantityInAddOrderEvenWhenWithdrawn() {
        UUID withdrawn = UUID.randomUUID();
        Cart cart = cartWith(PLAIN_SKU, 2);
        cart.addItem(withdrawn, 1, NOW);

        assertThat(query.items(cart.getId()))
                .containsExactly(new CartItemView(PLAIN_SKU, 2), new CartItemView(withdrawn, 1));
    }

    @Test
    void query_withdrawnProduct_staysAsUnavailableLineOutOfSubtotal() {
        UUID withdrawn = UUID.randomUUID();
        Cart cart = cartWith(PLAIN_SKU, 2);
        cart.addItem(withdrawn, 1, NOW);

        CartView view = query.get(cart.getId());

        assertThat(view.lines())
                .extracting(CartLineView::skuId, CartLineView::available)
                .containsExactly(tuple(PLAIN_SKU, true), tuple(withdrawn, false));
        assertThat(view.totalQuantity()).isEqualTo(3);
        assertThat(view.subtotal()).isEqualTo(new MoneyView(2_000_000, "VND"));
        assertThat(query.count(cart.getId())).isEqualTo(3);
    }

    @Test
    void query_onlyUnavailableLines_hasNoSubtotal() {
        Cart cart = cartWith(UUID.randomUUID(), 1);

        assertThat(query.get(cart.getId()).subtotal()).isNull();
        verify(skus).findPublished(List.of(cart.getLines().getFirst().skuId()));
    }

    private Cart cartWith(UUID skuId, int quantity) {
        Cart cart = Cart.forGuest(NOW);
        cart.addItem(skuId, quantity, NOW);
        when(carts.findById(cart.getId())).thenReturn(Optional.of(cart));
        return cart;
    }

    private static SkuSummaryView sku(UUID id, long list, Long sale) {
        return SkuSummaryView.builder()
                .skuId(id)
                .productSlug("evo-runner")
                .productName("Evo Runner")
                .colorwayCode("EVO1")
                .colorName("Midnight Black")
                .sizeLabel("42")
                .imageUrl("https://cdn.example/EVO1/1.webp")
                .listPrice(new MoneyView(list, "VND"))
                .salePrice(sale == null ? null : new MoneyView(sale, "VND"))
                .build();
    }
}
