package com.strideshop.cart.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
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
import org.mockito.ArgumentCaptor;
import org.springframework.dao.OptimisticLockingFailureException;

import com.strideshop.cart.application.dto.AddCartItemCommand;
import com.strideshop.cart.application.dto.CartContentsView;
import com.strideshop.cart.application.dto.CartItemView;
import com.strideshop.cart.application.dto.CartLineView;
import com.strideshop.cart.application.dto.CartOwner;
import com.strideshop.cart.application.dto.CartView;
import com.strideshop.cart.application.dto.ChangeCartItemCommand;
import com.strideshop.cart.application.dto.MergeCartCommand;
import com.strideshop.cart.application.dto.MergedCartView;
import com.strideshop.cart.application.dto.RemoveCartItemCommand;
import com.strideshop.cart.application.port.driven.CartRepositoryPort;
import com.strideshop.cart.application.port.driven.MergedCartsPort;
import com.strideshop.cart.domain.exception.CartItemNotFoundException;
import com.strideshop.cart.domain.exception.CartLineLimitExceededException;
import com.strideshop.cart.domain.exception.SkuNotFoundException;
import com.strideshop.cart.domain.exception.SkuOutOfStockException;
import com.strideshop.cart.domain.model.Cart;
import com.strideshop.cart.domain.model.CartLine;
import com.strideshop.catalog.application.dto.SkuSummaryView;
import com.strideshop.catalog.application.port.driving.SkuSummaryQueryUseCase;
import com.strideshop.common.application.dto.MoneyView;
import com.strideshop.inventory.application.dto.Availability;
import com.strideshop.inventory.application.dto.StockCheckView;
import com.strideshop.inventory.application.dto.StockCheckView.Coverage;
import com.strideshop.inventory.application.port.driving.CheckStockUseCase;
import com.strideshop.inventory.application.port.driving.GetAvailabilityUseCase;

/** CART-01 use cases with mocked ports: guest cart lifecycle, BD-06..08, stock flags (CART-03). */
class CartServicesTest {

    private static final Instant NOW = Instant.parse("2026-12-11T00:00:00Z");
    private static final Clock CLOCK = Clock.fixed(NOW, ZoneOffset.UTC);
    private static final UUID CUSTOMER = UUID.randomUUID();
    private static final UUID SALE_SKU = UUID.randomUUID();
    private static final UUID PLAIN_SKU = UUID.randomUUID();
    private static final String ORDER = "SS-2026-000042";

    private CartRepositoryPort carts;
    private MergedCartsPort mergedCarts;
    private SkuSummaryQueryUseCase skus;
    private GetAvailabilityUseCase availability;
    private CheckStockUseCase stock;
    private AddCartItemService add;
    private ChangeCartItemService change;
    private RemoveCartItemService remove;
    private CartQueryService query;
    private RestoreCartItemsService restore;
    private CartMerger merger;

    @BeforeEach
    void setUp() {
        carts = mock(CartRepositoryPort.class);
        mergedCarts = mock(MergedCartsPort.class);
        skus = mock(SkuSummaryQueryUseCase.class);
        availability = mock(GetAvailabilityUseCase.class);
        when(availability.levelsOf(anyCollection()))
                .thenAnswer(
                        invocation -> {
                            Collection<UUID> ids = invocation.getArgument(0);
                            return ids.stream()
                                    .collect(
                                            Collectors.toMap(
                                                    id -> id, id -> Availability.IN_STOCK));
                        });
        stock = mock(CheckStockUseCase.class);
        when(stock.coverageOf(anyMap()))
                .thenAnswer(
                        invocation -> {
                            Map<UUID, Integer> asked = invocation.getArgument(0);
                            return asked.keySet().stream()
                                    .collect(
                                            Collectors.toMap(
                                                    id -> id, id -> check(Coverage.IN_STOCK, 100)));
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
        CartViewAssembler assembler = new CartViewAssembler(skus, stock);
        CartFinder finder = new CartFinder(carts);
        add = new AddCartItemService(carts, finder, skus, availability, assembler, CLOCK);
        change = new ChangeCartItemService(carts, finder, assembler, CLOCK);
        remove = new RemoveCartItemService(carts, finder, assembler, CLOCK);
        query = new CartQueryService(carts, finder, assembler);
        restore = new RestoreCartItemsService(carts, mergedCarts, CLOCK);
        merger = new CartMerger(carts, mergedCarts, finder, assembler, CLOCK);
    }

    @Test
    void add_withoutCart_createsGuestCart() {
        CartView view = add.execute(new AddCartItemCommand(CartOwner.guest(null), SALE_SKU, 2));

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

        CartView view =
                add.execute(new AddCartItemCommand(CartOwner.guest(cart.getId()), SALE_SKU, 3));

        assertThat(view.id()).isEqualTo(cart.getId());
        assertThat(view.lines()).singleElement().extracting(CartLineView::quantity).isEqualTo(5);
    }

    @Test
    void add_toAFilledCart_asksTheCatalogOnce_forEveryLine() {
        Cart cart = cartWith(SALE_SKU, 1);

        CartView view =
                add.execute(new AddCartItemCommand(CartOwner.guest(cart.getId()), PLAIN_SKU, 1));

        assertThat(view.lines())
                .extracting(CartLineView::skuId, CartLineView::available)
                .containsExactly(tuple(SALE_SKU, true), tuple(PLAIN_SKU, true));
        verify(skus).findPublished(anyCollection());
    }

    @Test
    void add_overLimit_isConflictAndNothingSaved() {
        Cart cart = cartWith(SALE_SKU, 4);

        assertThatThrownBy(
                        () ->
                                add.execute(
                                        new AddCartItemCommand(
                                                CartOwner.guest(cart.getId()), SALE_SKU, 2)))
                .isInstanceOf(CartLineLimitExceededException.class);
        verify(carts, never()).save(any());
    }

    @Test
    void add_unknownOrUnpublishedSku_isNotFound() {
        assertThatThrownBy(
                        () ->
                                add.execute(
                                        new AddCartItemCommand(
                                                CartOwner.guest(null), UUID.randomUUID(), 1)))
                .isInstanceOf(SkuNotFoundException.class)
                .hasFieldOrPropertyWithValue("code", "SKU_NOT_FOUND");
        verify(carts, never()).save(any());
    }

    @Test
    void add_outOfStockSku_isConflictAndNothingSaved() {
        when(availability.levelsOf(List.of(PLAIN_SKU)))
                .thenReturn(Map.of(PLAIN_SKU, Availability.OUT));

        assertThatThrownBy(
                        () ->
                                add.execute(
                                        new AddCartItemCommand(
                                                CartOwner.guest(null), PLAIN_SKU, 1)))
                .isInstanceOf(SkuOutOfStockException.class)
                .hasFieldOrPropertyWithValue("code", "OUT_OF_STOCK");
        verify(carts, never()).save(any());
    }

    @Test
    void add_cookieForLostCart_startsNewCart() {
        UUID lost = UUID.randomUUID();
        when(carts.findById(lost)).thenReturn(Optional.empty());

        CartView view = add.execute(new AddCartItemCommand(CartOwner.guest(lost), PLAIN_SKU, 1));

        assertThat(view.id()).isNotEqualTo(lost);
    }

    @Test
    void change_setsQuantity() {
        Cart cart = cartWith(PLAIN_SKU, 1);

        CartView view =
                change.execute(
                        new ChangeCartItemCommand(CartOwner.guest(cart.getId()), PLAIN_SKU, 4));

        assertThat(view.totalQuantity()).isEqualTo(4);
        assertThat(view.subtotal()).isEqualTo(new MoneyView(4_000_000, "VND"));
    }

    @Test
    void change_missingLineOrCart_isNotFound() {
        Cart cart = cartWith(PLAIN_SKU, 1);

        assertThatThrownBy(
                        () ->
                                change.execute(
                                        new ChangeCartItemCommand(
                                                CartOwner.guest(cart.getId()), SALE_SKU, 2)))
                .isInstanceOf(CartItemNotFoundException.class);
        assertThatThrownBy(
                        () ->
                                change.execute(
                                        new ChangeCartItemCommand(
                                                CartOwner.guest(null), SALE_SKU, 2)))
                .isInstanceOf(CartItemNotFoundException.class);
    }

    @Test
    void remove_deletesLine() {
        Cart cart = cartWith(PLAIN_SKU, 1);
        cart.addItem(SALE_SKU, 1, NOW);

        CartView view =
                remove.execute(new RemoveCartItemCommand(CartOwner.guest(cart.getId()), PLAIN_SKU));

        assertThat(view.lines()).extracting(CartLineView::skuId).containsExactly(SALE_SKU);
    }

    @Test
    void remove_missingLineOrCart_isNotFound() {
        Cart cart = cartWith(PLAIN_SKU, 1);

        assertThatThrownBy(
                        () ->
                                remove.execute(
                                        new RemoveCartItemCommand(
                                                CartOwner.guest(cart.getId()), SALE_SKU)))
                .isInstanceOf(CartItemNotFoundException.class)
                .hasFieldOrPropertyWithValue("code", "CART_ITEM_NOT_FOUND");
        assertThatThrownBy(
                        () ->
                                remove.execute(
                                        new RemoveCartItemCommand(CartOwner.guest(null), SALE_SKU)))
                .isInstanceOf(CartItemNotFoundException.class);
        verify(carts, never()).save(any());
    }

    /** Q-2: placing an order takes out exactly what it bought, from the cart it quoted. */
    @Test
    void purchasedItems_areTakenOut_otherLinesStay() {
        Cart cart = cartWith(PLAIN_SKU, 3);
        cart.addItem(SALE_SKU, 1, NOW);
        atVersion(cart, 7);
        RemovePurchasedItemsService service = new RemovePurchasedItemsService(carts, CLOCK);

        service.remove(cart.getId(), 7, Map.of(PLAIN_SKU, 2));

        assertThat(cart.getLines())
                .containsExactly(new CartLine(PLAIN_SKU, 1), new CartLine(SALE_SKU, 1));
        verify(carts).save(cart);
    }

    /** U-1, B-4: another tab changed the cart, or ordered it, since the quote. */
    @Test
    void purchasedItems_fromAnotherVersionOfTheCart_changeNothing() {
        Cart cart = cartWith(PLAIN_SKU, 3);
        atVersion(cart, 8);
        RemovePurchasedItemsService service = new RemovePurchasedItemsService(carts, CLOCK);

        assertThatThrownBy(() -> service.remove(cart.getId(), 7, Map.of(PLAIN_SKU, 2)))
                .isInstanceOf(OptimisticLockingFailureException.class);
        assertThatThrownBy(() -> service.remove(UUID.randomUUID(), 7, Map.of(PLAIN_SKU, 2)))
                .isInstanceOf(OptimisticLockingFailureException.class); // no such cart
        assertThat(cart.getLines()).containsExactly(new CartLine(PLAIN_SKU, 3));
        verify(carts, never()).save(any());
    }

    /**
     * B-7: an order ended unpaid; its items come back to the account's cart, capped at 5, and the
     * cart says so (REV-08).
     */
    @Test
    void restore_putsTheItemsBackInTheAccountsCart_cappedPerSize_andRemembersWhy() {
        Cart mine = Cart.forCustomer(CUSTOMER, NOW);
        mine.addItem(PLAIN_SKU, 4, NOW);
        when(carts.findByCustomerId(CUSTOMER)).thenReturn(Optional.of(mine));

        restore.restore(ORDER, CUSTOMER, UUID.randomUUID(), Map.of(PLAIN_SKU, 2, SALE_SKU, 1));

        assertThat(mine.getLines())
                .containsExactlyInAnyOrder(new CartLine(PLAIN_SKU, 5), new CartLine(SALE_SKU, 1));
        assertThat(mine.getRestoredFrom()).isEqualTo(ORDER);
        assertThat(mine.isRestoredCapped()).isTrue();
        verify(carts).save(mine);
    }

    @Test
    void restore_forAMemberWithoutACart_startsOne() {
        when(carts.findByCustomerId(CUSTOMER)).thenReturn(Optional.empty());

        restore.restore(ORDER, CUSTOMER, null, Map.of(PLAIN_SKU, 2));

        ArgumentCaptor<Cart> saved = ArgumentCaptor.forClass(Cart.class);
        verify(carts).save(saved.capture());
        assertThat(saved.getValue().getCustomerId()).isEqualTo(CUSTOMER);
        assertThat(saved.getValue().getLines()).containsExactly(new CartLine(PLAIN_SKU, 2));
        assertThat(saved.getValue().isRestoredCapped()).isFalse();
    }

    @Test
    void restore_forAGuest_usesTheOrdersCart() {
        Cart guest = cartWith(SALE_SKU, 1);

        restore.restore(ORDER, null, guest.getId(), Map.of(PLAIN_SKU, 1));

        assertThat(guest.getLines())
                .containsExactly(new CartLine(SALE_SKU, 1), new CartLine(PLAIN_SKU, 1));
        verify(carts).save(guest);
    }

    /** REV-08: the guest signed in on that browser and the cart became the account's cart. */
    @Test
    void restore_forAGuestWhoseCartWasClaimed_usesThatCart() {
        Cart claimed = cartWith(SALE_SKU, 1);
        claimed.claimBy(CUSTOMER, NOW);

        restore.restore(ORDER, null, claimed.getId(), Map.of(PLAIN_SKU, 1));

        assertThat(claimed.getLines()).contains(new CartLine(PLAIN_SKU, 1));
        verify(carts).save(claimed);
    }

    /** REV-08: signing in merged the guest cart into the account's cart and deleted it. */
    @Test
    void restore_forAGuestWhoseCartWasMerged_goesToTheAccountsCart() {
        UUID merged = UUID.randomUUID();
        Cart mine = Cart.forCustomer(CUSTOMER, NOW);
        when(mergedCarts.customerOf(merged)).thenReturn(Optional.of(CUSTOMER));
        when(carts.findByCustomerId(CUSTOMER)).thenReturn(Optional.of(mine));

        restore.restore(ORDER, null, merged, Map.of(PLAIN_SKU, 1));

        assertThat(mine.getLines()).containsExactly(new CartLine(PLAIN_SKU, 1));
        assertThat(mine.getRestoredFrom()).isEqualTo(ORDER);
    }

    @Test
    void restore_forAGuestWhoseCartIsGone_isSkipped() {
        restore.restore(ORDER, null, UUID.randomUUID(), Map.of(PLAIN_SKU, 1));
        restore.restore(ORDER, null, null, Map.of(PLAIN_SKU, 1));

        verify(carts, never()).save(any());
    }

    @Test
    void signedIn_firstAdd_createsACartThatBelongsToTheAccount() {
        add.execute(new AddCartItemCommand(CartOwner.customer(CUSTOMER), PLAIN_SKU, 1));

        ArgumentCaptor<Cart> saved = ArgumentCaptor.forClass(Cart.class);
        verify(carts).save(saved.capture());
        assertThat(saved.getValue().getCustomerId()).isEqualTo(CUSTOMER);
    }

    @Test
    void cookie_neverOpensACartThatBelongsToAnAccount() {
        Cart mine = cartWith(PLAIN_SKU, 2);
        mine.claimBy(CUSTOMER, NOW);
        when(carts.findByCustomerId(CUSTOMER)).thenReturn(Optional.of(mine));

        assertThat(query.count(CartOwner.guest(mine.getId()))).isZero();
        assertThat(query.findId(CartOwner.guest(mine.getId()))).isEmpty();
        assertThat(query.findId(CartOwner.customer(CUSTOMER))).contains(mine.getId());
        assertThat(query.count(new CartOwner(CUSTOMER, UUID.randomUUID()))).isEqualTo(2);
    }

    @Test
    void merge_intoAnExistingCart_deletesTheGuestCart_inTheSameTransaction() {
        Cart guest = cartWith(PLAIN_SKU, 4);
        Cart mine = Cart.forCustomer(CUSTOMER, NOW);
        mine.addItem(PLAIN_SKU, 3, NOW);
        when(carts.findByCustomerId(CUSTOMER)).thenReturn(Optional.of(mine));

        MergedCartView merged = merger.merge(new MergeCartCommand(CUSTOMER, guest.getId()));

        assertThat(merged.cart().totalQuantity()).isEqualTo(5);
        assertThat(merged.cappedSkuIds()).containsExactly(PLAIN_SKU);
        verify(carts).delete(guest);
        verify(carts).save(mine);
        // REV-08: an unpaid order of the deleted cart still finds its way back
        verify(mergedCarts).record(guest.getId(), CUSTOMER, NOW);
    }

    @Test
    void merge_withoutGuestCart_writesNothing() {
        MergedCartView merged = merger.merge(new MergeCartCommand(CUSTOMER, null));

        assertThat(merged.cart()).isEqualTo(CartView.empty());
        verify(carts, never()).save(any());
        verify(carts, never()).delete(any());
    }

    @Test
    void merge_losingARace_triesAgain_butNotForever() {
        CartMerger racing = mock(CartMerger.class);
        MergeCartCommand command = new MergeCartCommand(CUSTOMER, UUID.randomUUID());
        MergedCartView done = new MergedCartView(CartView.empty(), List.of());
        when(racing.merge(command))
                .thenThrow(new OptimisticLockingFailureException("raced"))
                .thenReturn(done)
                .thenThrow(new OptimisticLockingFailureException("raced"));
        MergeCartService service = new MergeCartService(racing);

        assertThat(service.merge(command)).isEqualTo(done);
        assertThatThrownBy(() -> service.merge(command))
                .isInstanceOf(OptimisticLockingFailureException.class);
        verify(racing, times(2 + MergeCartService.MAX_ATTEMPTS)).merge(command);
    }

    @Test
    void query_noCart_isEmpty() {
        UUID lost = UUID.randomUUID();
        when(carts.findById(lost)).thenReturn(Optional.empty());

        assertThat(query.get(CartOwner.guest(null))).isEqualTo(CartView.empty());
        assertThat(query.get(CartOwner.guest(lost))).isEqualTo(CartView.empty());
        assertThat(query.count(CartOwner.guest(null))).isZero();
        assertThat(query.count(CartOwner.guest(lost))).isZero();
        assertThat(query.contents(null)).isEqualTo(CartContentsView.empty());
        assertThat(query.contents(lost)).isEqualTo(CartContentsView.empty());
    }

    @Test
    void query_contents_comeFromOneReadOfTheCart() {
        UUID cartId = UUID.randomUUID();
        CartContentsView stored = new CartContentsView(7L, List.of(new CartItemView(PLAIN_SKU, 2)));
        when(carts.findContents(cartId)).thenReturn(Optional.of(stored));

        assertThat(query.contents(cartId)).isEqualTo(stored);
    }

    @Test
    void query_withdrawnProduct_staysAsUnavailableLineOutOfSubtotal() {
        UUID withdrawn = UUID.randomUUID();
        Cart cart = cartWith(PLAIN_SKU, 2);
        cart.addItem(withdrawn, 1, NOW);

        CartView view = query.get(CartOwner.guest(cart.getId()));

        assertThat(view.lines())
                .extracting(CartLineView::skuId, CartLineView::available)
                .containsExactly(tuple(PLAIN_SKU, true), tuple(withdrawn, false));
        assertThat(view.totalQuantity()).isEqualTo(3);
        assertThat(view.subtotal()).isEqualTo(new MoneyView(2_000_000, "VND"));
        assertThat(query.count(CartOwner.guest(cart.getId()))).isEqualTo(3);
    }

    @Test
    void query_flagsEachLine_withWhetherStockCoversItsQuantity() {
        UUID withdrawn = UUID.randomUUID();
        Cart cart = cartWith(SALE_SKU, 3);
        cart.addItem(PLAIN_SKU, 1, NOW);
        cart.addItem(withdrawn, 1, NOW);
        when(stock.coverageOf(Map.of(SALE_SKU, 3, PLAIN_SKU, 1)))
                .thenReturn(
                        Map.of(
                                SALE_SKU,
                                check(Coverage.SHORT, 2),
                                PLAIN_SKU,
                                check(Coverage.OUT, 0)));

        CartView view = query.get(CartOwner.guest(cart.getId()));

        // Q-4: the quantity picker stops at what can be bought, never shows the real stock
        assertThat(view.lines())
                .extracting(CartLineView::skuId, CartLineView::stock, CartLineView::maxQuantity)
                .containsExactly(
                        tuple(SALE_SKU, "SHORT", 2),
                        tuple(PLAIN_SKU, "OUT", 0),
                        tuple(withdrawn, null, 0));
        // One question for the whole cart; a withdrawn line has nothing to buy, so it is not asked
        verify(stock).coverageOf(Map.of(SALE_SKU, 3, PLAIN_SKU, 1));
    }

    @Test
    void change_flagsTheLine_forItsNewQuantity() {
        Cart cart = cartWith(SALE_SKU, 4);
        when(stock.coverageOf(Map.of(SALE_SKU, 2)))
                .thenReturn(Map.of(SALE_SKU, check(Coverage.SHORT, 1)));

        CartView view =
                change.execute(
                        new ChangeCartItemCommand(CartOwner.guest(cart.getId()), SALE_SKU, 2));

        assertThat(view.lines().getFirst().stock()).isEqualTo("SHORT");
        verify(stock).coverageOf(Map.of(SALE_SKU, 2));
    }

    @Test
    void query_onlyUnavailableLines_hasNoSubtotal() {
        Cart cart = cartWith(UUID.randomUUID(), 1);

        assertThat(query.get(CartOwner.guest(cart.getId())).subtotal()).isNull();
        verify(skus).findPublished(List.of(cart.getLines().getFirst().skuId()));
    }

    private static StockCheckView check(Coverage coverage, int orderable) {
        return new StockCheckView(coverage, orderable);
    }

    private void atVersion(Cart cart, long version) {
        when(carts.findContents(cart.getId()))
                .thenReturn(Optional.of(new CartContentsView(version, List.of())));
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
