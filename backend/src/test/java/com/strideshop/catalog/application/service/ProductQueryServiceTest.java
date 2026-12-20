package com.strideshop.catalog.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Currency;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.strideshop.catalog.application.dto.ProductDetailView;
import com.strideshop.catalog.application.dto.ProductDetailView.SizeView;
import com.strideshop.catalog.application.port.driven.ProductRepositoryPort;
import com.strideshop.catalog.domain.exception.ProductNotFoundException;
import com.strideshop.catalog.domain.model.Badge;
import com.strideshop.catalog.domain.model.Colorway;
import com.strideshop.catalog.domain.model.Gender;
import com.strideshop.catalog.domain.model.Product;
import com.strideshop.catalog.domain.model.ProductLine;
import com.strideshop.catalog.domain.model.Size;
import com.strideshop.common.application.dto.MoneyView;
import com.strideshop.common.domain.model.Money;
import com.strideshop.inventory.application.dto.Availability;
import com.strideshop.inventory.application.port.driving.GetAvailabilityUseCase;

class ProductQueryServiceTest {

    private static final Currency VND = Currency.getInstance("VND");
    private static final Instant RELEASED = Instant.parse("2026-12-01T00:00:00Z");
    private static final Clock TEN_DAYS_LATER =
            Clock.fixed(RELEASED.plusSeconds(10 * 86_400), ZoneOffset.UTC);

    private ProductRepositoryPort products;
    private GetAvailabilityUseCase availability;
    private ProductQueryService service;

    private Product product;
    private Colorway white;

    @BeforeEach
    @SuppressWarnings("unchecked")
    void setUp() {
        products = mock(ProductRepositoryPort.class);
        availability = mock(GetAvailabilityUseCase.class);
        // the contract: every SKU asked about is in the answer
        when(availability.forColorway(anyList()))
                .thenAnswer(
                        call ->
                                ((java.util.List<UUID>) call.getArgument(0))
                                        .stream()
                                                .collect(
                                                        java.util.stream.Collectors.toMap(
                                                                id -> id,
                                                                id -> Availability.IN_STOCK)));
        service = new ProductQueryService(products, availability, TEN_DAYS_LATER);

        product =
                Product.draft(
                        "Mesa Classic", ProductLine.HERITAGE, Gender.UNISEX, UUID.randomUUID());
        product.describe("Classic court shoe.");
        white = product.addColorway("TC75806", "Arctic White", Set.of("white"), vnd(2_500_000));
        white.changePrice(vnd(2_500_000), vnd(2_000_000));
        white.addImage("https://cdn.example/tc75806/1.webp");
        white.addBadge(Badge.TRENDING);
        white.addSku(new Size("41", 410));
        white.addSku(new Size("40 2/3", 407));
        white.addSku(new Size("40", 400));
        Colorway black =
                product.addColorway("TC75807", "Midnight Black", Set.of("black"), vnd(2_600_000));
        black.addImage("https://cdn.example/tc75807/1.webp");
        black.addImage("https://cdn.example/tc75807/2.webp");
        black.addSku(new Size("42", 420));
        product.publish(RELEASED);
        product.addColorway("TC75808", "Pink", Set.of("pink"), vnd(2_600_000));
    }

    @Test
    void getByColorwayCode_returnsColorwayWithSizesPriceAndBadges() {
        when(products.findByColorwayCode("TC75806")).thenReturn(Optional.of(product));
        UUID size40 = white.findSku("40").orElseThrow().getId();
        UUID size40TwoThirds = white.findSku("40 2/3").orElseThrow().getId();
        UUID size41 = white.findSku("41").orElseThrow().getId();
        when(availability.forColorway(anyList()))
                .thenReturn(
                        Map.of(
                                size40,
                                Availability.OUT,
                                size40TwoThirds,
                                Availability.IN_STOCK,
                                size41,
                                Availability.IN_STOCK));

        ProductDetailView view = service.getByColorwayCode("TC75806");

        assertThat(view.productSlug()).isEqualTo("mesa-classic");
        assertThat(view.description()).isEqualTo("Classic court shoe.");
        assertThat(view.line()).isEqualTo("HERITAGE");
        assertThat(view.gender()).isEqualTo("UNISEX");
        assertThat(view.colorway().code()).isEqualTo("TC75806");
        assertThat(view.colorway().images()).containsExactly("https://cdn.example/tc75806/1.webp");
        assertThat(view.colorway().sizes())
                .containsExactly(
                        new SizeView(size40, "40", "OUT"),
                        new SizeView(size40TwoThirds, "40 2/3", "IN_STOCK"),
                        new SizeView(size41, "41", "IN_STOCK"));
        assertThat(view.colorway().price().list()).isEqualTo(new MoneyView(2_500_000, "VND"));
        assertThat(view.colorway().price().sale()).isEqualTo(new MoneyView(2_000_000, "VND"));
        assertThat(view.colorway().price().discountPercent()).isEqualTo(20);
        assertThat(view.colorway().badges()).containsExactly("NEW", "TRENDING");
    }

    @Test
    void getByColorwayCode_listsOtherColorwaysWithFirstImage() {
        when(products.findByColorwayCode("TC75806")).thenReturn(Optional.of(product));

        assertThat(service.getByColorwayCode("TC75806").otherColorways())
                .containsExactly(
                        new ProductDetailView.ColorwaySummary(
                                "TC75807", "Midnight Black", "https://cdn.example/tc75807/1.webp"),
                        new ProductDetailView.ColorwaySummary("TC75808", "Pink", null));
    }

    @Test
    void getByColorwayCode_withoutSale_hasNoSalePriceOrDiscount() {
        when(products.findByColorwayCode("TC75807")).thenReturn(Optional.of(product));

        ProductDetailView view = service.getByColorwayCode("TC75807");

        assertThat(view.colorway().price().list()).isEqualTo(new MoneyView(2_600_000, "VND"));
        assertThat(view.colorway().price().sale()).isNull();
        assertThat(view.colorway().price().discountPercent()).isNull();
        assertThat(view.colorway().badges()).containsExactly("NEW");
    }

    @Test
    void getByColorwayCode_unknownCode_isNotFound() {
        when(products.findByColorwayCode("ZZZZ99")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.getByColorwayCode("ZZZZ99"))
                .isInstanceOf(ProductNotFoundException.class)
                .hasMessageContaining("ZZZZ99");
    }

    @Test
    void getByColorwayCode_draftProduct_isNotFound() {
        Product draft =
                Product.draft("Lynx Court", ProductLine.HERITAGE, Gender.MEN, UUID.randomUUID());
        draft.addColorway("IG0001", "Blue", Set.of("blue"), vnd(2_000_000));
        when(products.findByColorwayCode("IG0001")).thenReturn(Optional.of(draft));

        assertThatThrownBy(() -> service.getByColorwayCode("IG0001"))
                .isInstanceOf(ProductNotFoundException.class);
    }

    @Test
    void getByColorwayCode_archivedProduct_isNotFound() {
        product.archive();
        when(products.findByColorwayCode("TC75806")).thenReturn(Optional.of(product));

        assertThatThrownBy(() -> service.getByColorwayCode("TC75806"))
                .isInstanceOf(ProductNotFoundException.class);
    }

    private static Money vnd(long amount) {
        return Money.ofMinor(amount, VND);
    }
}
