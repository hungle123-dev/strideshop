package com.strideshop.catalog.domain.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Currency;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import com.strideshop.catalog.domain.exception.DuplicateSizeException;
import com.strideshop.catalog.domain.exception.InvalidPriceException;
import com.strideshop.catalog.domain.exception.InvalidProductException;
import com.strideshop.common.domain.model.Money;

class ColorwayTest {

    private static final Currency USD = Currency.getInstance("USD");

    private Colorway colorway;

    private static Money usd(long cents) {
        return Money.ofMinor(cents, USD);
    }

    @BeforeEach
    void setUp() {
        Product product =
                Product.draft(
                        "Mesa Classic", ProductLine.HERITAGE, Gender.UNISEX, UUID.randomUUID());
        colorway =
                product.addColorway(
                        "TC75806",
                        "Arctic White / Midnight Black",
                        Set.of("white", "black"),
                        usd(11000));
    }

    @Nested
    class Pricing {

        @Test
        void withoutSale_effectivePriceIsListPrice() {
            assertThat(colorway.getSalePrice()).isNull();
            assertThat(colorway.effectivePrice()).isEqualTo(usd(11000));
            assertThat(colorway.discountPercent()).isEmpty();
            assertThat(colorway.isOnSale()).isFalse();
        }

        @Test
        void withSale_effectivePriceIsSalePrice_andDiscountComputed() {
            colorway.changePrice(usd(11000), usd(6600));

            assertThat(colorway.getSalePrice()).isEqualTo(usd(6600));
            assertThat(colorway.effectivePrice()).isEqualTo(usd(6600));
            assertThat(colorway.discountPercent()).hasValue(40);
            assertThat(colorway.isOnSale()).isTrue();
        }

        @Test
        void salePrice_mustBeBelowListPrice() {
            assertThatThrownBy(() -> colorway.changePrice(usd(11000), usd(11000)))
                    .isInstanceOf(InvalidPriceException.class)
                    .hasFieldOrPropertyWithValue("code", "INVALID_PRICE");
        }

        @Test
        void salePrice_mustBePositive() {
            assertThatThrownBy(() -> colorway.changePrice(usd(11000), usd(0)))
                    .isInstanceOf(InvalidPriceException.class);
        }

        @Test
        void listPrice_mustBePositive() {
            assertThatThrownBy(() -> colorway.changePrice(usd(0), null))
                    .isInstanceOf(InvalidPriceException.class);
        }

        @Test
        void removingSale_restoresListPrice() {
            colorway.changePrice(usd(11000), usd(6600));

            colorway.changePrice(usd(12000), null);

            assertThat(colorway.effectivePrice()).isEqualTo(usd(12000));
            assertThat(colorway.getSalePrice()).isNull();
        }
    }

    @Nested
    class Skus {

        @Test
        void addSku_buildsCodeFromColorwayAndSize() {
            Sku sku = colorway.addSku(new Size("40 2/3", 406));

            assertThat(sku.getCode()).isEqualTo("TC75806-40_2_3");
            assertThat(sku.getId()).isNotNull();
            assertThat(colorway.getId()).isNotNull();
            assertThat(sku.getSize()).isEqualTo(new Size("40 2/3", 406));
            assertThat(sku).hasToString("TC75806-40_2_3");
        }

        @Test
        void skus_areSortedBySizeOrder() {
            colorway.addSku(new Size("43", 430));
            colorway.addSku(new Size("40 2/3", 406));
            colorway.addSku(new Size("40", 400));

            assertThat(colorway.getSkus())
                    .extracting(s -> s.getSize().label())
                    .containsExactly("40", "40 2/3", "43");
        }

        @Test
        void addSku_rejectsDuplicateSize() {
            colorway.addSku(new Size("42", 420));

            assertThatThrownBy(() -> colorway.addSku(new Size("42", 420)))
                    .isInstanceOf(DuplicateSizeException.class)
                    .hasFieldOrPropertyWithValue("code", "DUPLICATE_SIZE");
        }

        @Test
        void findSku_bySizeLabel() {
            Sku sku = colorway.addSku(new Size("42", 420));

            assertThat(colorway.findSku("42")).containsSame(sku);
            assertThat(colorway.findSku("50")).isEmpty();
        }

        @Test
        void skus_areReadOnlyFromOutside() {
            assertThatThrownBy(() -> colorway.getSkus().clear())
                    .isInstanceOf(UnsupportedOperationException.class);
        }
    }

    @Nested
    class ImagesAndBadges {

        @Test
        void images_keepInsertionOrder_andRejectBlank() {
            colorway.addImage("https://cdn.example/1.webp");
            colorway.addImage(" https://cdn.example/2.webp ");

            assertThat(colorway.getImages())
                    .containsExactly("https://cdn.example/1.webp", "https://cdn.example/2.webp");
            assertThatThrownBy(() -> colorway.addImage(" "))
                    .isInstanceOf(IllegalArgumentException.class);
        }

        @Test
        void newBadge_cannotBeAssignedManually() {
            assertThatThrownBy(() -> colorway.addBadge(Badge.NEW))
                    .isInstanceOf(InvalidProductException.class);
        }

        @Test
        void removeBadge() {
            colorway.addBadge(Badge.BEST_SELLER);

            colorway.removeBadge(Badge.BEST_SELLER);

            assertThat(colorway.getBadges()).isEmpty();
        }
    }

    @Test
    void builder_rebuildsStoredColorway() {
        Sku sku =
                Sku.builder()
                        .id(UUID.randomUUID())
                        .code("TC75806-42")
                        .size(new Size("42", 420))
                        .build();

        Colorway stored =
                Colorway.builder()
                        .id(UUID.randomUUID())
                        .code("TC75806")
                        .colorName("White")
                        .colorFamilies(Set.of("white"))
                        .listPrice(usd(11000))
                        .salePrice(usd(8800))
                        .images(List.of("https://cdn.example/1.webp"))
                        .badges(Set.of(Badge.TRENDING))
                        .skus(List.of(sku))
                        .build();

        assertThat(stored.discountPercent()).hasValue(20);
        assertThat(stored.getImages()).hasSize(1);
        assertThat(stored.getBadges()).containsExactly(Badge.TRENDING);
        assertThat(stored.findSku("42")).containsSame(sku);
    }

    @Test
    void sizes_sortByOrderNotLabel() {
        List<Size> sizes = new ArrayList<>(List.of(new Size("10", 100), new Size("9.5", 95)));

        Collections.sort(sizes);

        assertThat(sizes).extracting(Size::label).containsExactly("9.5", "10");
        assertThat(new Size(" 42 ", 420).label()).isEqualTo("42");
        assertThatThrownBy(() -> new Size(" ", 1)).isInstanceOf(IllegalArgumentException.class);
    }
}
