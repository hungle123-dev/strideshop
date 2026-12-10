package com.strideshop.catalog.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.strideshop.shared.domain.DomainException;
import com.strideshop.shared.domain.Money;
import java.util.Currency;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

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
            ProductId.newId(), "Samba OG", ProductLine.ORIGINALS, Gender.UNISEX, UUID.randomUUID());
    colorway =
        product.addColorway(
            new ArticleCode("B75806"),
            "Cloud White / Core Black",
            Set.of("white", "black"),
            usd(11000));
  }

  @Nested
  class Pricing {
    @Test
    void withoutSale_effectivePriceIsListPrice() {
      assertThat(colorway.salePrice()).isEmpty();
      assertThat(colorway.effectivePrice()).isEqualTo(usd(11000));
      assertThat(colorway.discountPercent()).isEmpty();
      assertThat(colorway.isOnSale()).isFalse();
    }

    @Test
    void withSale_effectivePriceIsSalePrice_andDiscountComputed() {
      colorway.changePrice(usd(11000), usd(6600));

      assertThat(colorway.effectivePrice()).isEqualTo(usd(6600));
      assertThat(colorway.discountPercent()).hasValue(40);
      assertThat(colorway.isOnSale()).isTrue();
    }

    @Test
    void salePriceMustBeBelowListPrice() {
      assertThatThrownBy(() -> colorway.changePrice(usd(11000), usd(11000)))
          .isInstanceOf(DomainException.class)
          .extracting(e -> ((DomainException) e).code())
          .isEqualTo("INVALID_PRICE");
    }

    @Test
    void salePriceMustBePositive() {
      assertThatThrownBy(() -> colorway.changePrice(usd(11000), usd(0)))
          .isInstanceOf(DomainException.class);
    }

    @Test
    void listPriceMustBePositive() {
      assertThatThrownBy(() -> colorway.changePrice(usd(0), null))
          .isInstanceOf(DomainException.class);
    }

    @Test
    void removingSale_restoresListPrice() {
      colorway.changePrice(usd(11000), usd(6600));

      colorway.changePrice(usd(12000), null);

      assertThat(colorway.effectivePrice()).isEqualTo(usd(12000));
      assertThat(colorway.salePrice()).isEmpty();
    }
  }

  @Nested
  class Skus {
    @Test
    void addSku_buildsCodeFromColorwayAndSize() {
      Sku sku = colorway.addSku(new Size("42", 420));

      assertThat(sku.code()).isEqualTo("B75806-42");
      assertThat(sku.id()).isNotNull();
      assertThat(sku.size()).isEqualTo(new Size("42", 420));
    }

    @Test
    void skus_areSortedBySizeOrder() {
      colorway.addSku(new Size("43", 430));
      colorway.addSku(new Size("40 2/3", 406));
      colorway.addSku(new Size("40", 400));

      assertThat(colorway.skus())
          .extracting(s -> s.size().label())
          .containsExactly("40", "40 2/3", "43");
    }

    @Test
    void duplicateSize_isRejected() {
      colorway.addSku(new Size("42", 420));

      assertThatThrownBy(() -> colorway.addSku(new Size("42", 420)))
          .isInstanceOf(DomainException.class)
          .extracting(e -> ((DomainException) e).code())
          .isEqualTo("DUPLICATE_SIZE");
    }

    @Test
    void findSkuBySizeLabel() {
      Sku sku = colorway.addSku(new Size("42", 420));

      assertThat(colorway.sku("42")).contains(sku);
      assertThat(colorway.sku("50")).isEmpty();
    }

    @Test
    void skusAreReadOnlyFromOutside() {
      assertThatThrownBy(() -> colorway.skus().clear())
          .isInstanceOf(UnsupportedOperationException.class);
    }
  }

  @Test
  void images_keepInsertionOrder_andRejectBlank() {
    colorway.addImage("https://cdn.example/1.webp");
    colorway.addImage("https://cdn.example/2.webp");

    assertThat(colorway.images())
        .containsExactly("https://cdn.example/1.webp", "https://cdn.example/2.webp");
    assertThatThrownBy(() -> colorway.addImage(" ")).isInstanceOf(IllegalArgumentException.class);
  }

  @Test
  void salePrice_isExposedWhenSet() {
    colorway.changePrice(usd(11000), usd(8800));

    assertThat(colorway.salePrice()).contains(usd(8800));
  }
}
