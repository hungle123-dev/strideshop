package com.strideshop.catalog.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.strideshop.shared.domain.DomainException;
import com.strideshop.shared.domain.Money;
import java.time.Duration;
import java.time.Instant;
import java.util.Currency;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

class ProductTest {

  private static final Currency USD = Currency.getInstance("USD");
  private static final Instant NOW = Instant.parse("2026-12-10T00:00:00Z");

  private Product product;

  @BeforeEach
  void setUp() {
    product =
        Product.draft(
            ProductId.newId(),
            "Evo Runner 2",
            ProductLine.PERFORMANCE,
            Gender.MEN,
            UUID.randomUUID());
  }

  private static Money usd(long cents) {
    return Money.ofMinor(cents, USD);
  }

  private Colorway addPublishableColorway(String code) {
    Colorway c =
        product.addColorway(new ArticleCode(code), "Core Black", Set.of("black"), usd(15000));
    c.addImage("https://cdn.example/" + code + "/1.webp");
    c.addSku(new Size("42", 420));
    return c;
  }

  @Nested
  class Draft {
    @Test
    void newProduct_isDraft_withSlugFromName() {
      assertThat(product.status()).isEqualTo(ProductStatus.DRAFT);
      assertThat(product.slug()).isEqualTo(new Slug("evo-runner-2"));
      assertThat(product.colorways()).isEmpty();
    }

    @Test
    void blankName_isRejected() {
      assertThatThrownBy(
              () ->
                  Product.draft(
                      ProductId.newId(), " ", ProductLine.ORIGINALS, Gender.MEN, UUID.randomUUID()))
          .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void attributes_canBeSetAndAreReadOnlyFromOutside() {
      product.setAttribute("sport", "running");

      assertThat(product.attributes()).containsEntry("sport", "running");
      assertThatThrownBy(() -> product.attributes().put("x", "y"))
          .isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    void promotionExclusion_flag() {
      assertThat(product.isPromotionExcluded()).isFalse();
      product.excludeFromPromotions();
      assertThat(product.isPromotionExcluded()).isTrue();
    }
  }

  @Nested
  class Colorways {
    @Test
    void addColorway_withUniqueCode() {
      Colorway c =
          product.addColorway(new ArticleCode("KK3189"), "Core Black", Set.of("black"), usd(15000));

      assertThat(product.colorways()).containsExactly(c);
      assertThat(product.colorway(new ArticleCode("KK3189"))).contains(c);
      assertThat(c.colorFamilies()).containsExactly("black");
    }

    @Test
    void duplicateColorwayCode_isRejected() {
      product.addColorway(new ArticleCode("KK3189"), "Black", Set.of("black"), usd(15000));

      assertThatThrownBy(
              () ->
                  product.addColorway(
                      new ArticleCode("KK3189"), "White", Set.of("white"), usd(15000)))
          .isInstanceOf(DomainException.class)
          .extracting(e -> ((DomainException) e).code())
          .isEqualTo("DUPLICATE_COLORWAY");
    }

    @Test
    void colorwayNeedsAtLeastOneColorFamily() {
      assertThatThrownBy(
              () -> product.addColorway(new ArticleCode("KK3189"), "Black", Set.of(), usd(15000)))
          .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void unknownColorway_isEmpty() {
      assertThat(product.colorway(new ArticleCode("NOPE01"))).isEmpty();
    }
  }

  @Nested
  class Publishing {
    @Test
    void publish_withCompleteColorway_setsPublishedAndReleaseDate() {
      addPublishableColorway("KK3189");

      product.publish(NOW);

      assertThat(product.status()).isEqualTo(ProductStatus.PUBLISHED);
      assertThat(product.releasedAt()).contains(NOW);
    }

    @Test
    void publish_withoutColorway_isRejected() {
      assertThatThrownBy(() -> product.publish(NOW))
          .isInstanceOf(DomainException.class)
          .extracting(e -> ((DomainException) e).code())
          .isEqualTo("PRODUCT_NOT_PUBLISHABLE");
    }

    @Test
    void publish_withColorwayMissingImage_isRejected() {
      Colorway c =
          product.addColorway(new ArticleCode("KK3189"), "Black", Set.of("black"), usd(15000));
      c.addSku(new Size("42", 420));

      assertThatThrownBy(() -> product.publish(NOW)).isInstanceOf(DomainException.class);
    }

    @Test
    void publish_withColorwayMissingSku_isRejected() {
      Colorway c =
          product.addColorway(new ArticleCode("KK3189"), "Black", Set.of("black"), usd(15000));
      c.addImage("https://cdn.example/1.webp");

      assertThatThrownBy(() -> product.publish(NOW)).isInstanceOf(DomainException.class);
    }

    @Test
    void republish_keepsOriginalReleaseDate() {
      addPublishableColorway("KK3189");
      product.publish(NOW);
      product.archive();

      product.publish(NOW.plus(Duration.ofDays(5)));

      assertThat(product.releasedAt()).contains(NOW);
    }

    @Test
    void archive_hidesProduct() {
      addPublishableColorway("KK3189");
      product.publish(NOW);

      product.archive();

      assertThat(product.status()).isEqualTo(ProductStatus.ARCHIVED);
    }
  }

  @Nested
  class Badges {
    // FR-CAT-07: NEW badge lasts 30 days after release
    @Test
    void newBadge_within30Days() {
      Colorway c = addPublishableColorway("KK3189");
      product.publish(NOW);

      assertThat(product.badgesOf(c, NOW.plus(Duration.ofDays(29)))).contains(Badge.NEW);
      assertThat(product.badgesOf(c, NOW.plus(Duration.ofDays(31)))).doesNotContain(Badge.NEW);
    }

    @Test
    void draftProduct_isNeverNew() {
      Colorway c = addPublishableColorway("KK3189");

      assertThat(product.isNew(NOW)).isFalse();
      assertThat(product.badgesOf(c, NOW)).isEmpty();
    }

    @Test
    void manualBadges_areCombinedWithNew() {
      Colorway c = addPublishableColorway("KK3189");
      c.addBadge(Badge.BEST_SELLER);
      product.publish(NOW);

      assertThat(product.badgesOf(c, NOW)).containsExactlyInAnyOrder(Badge.NEW, Badge.BEST_SELLER);
    }

    @Test
    void newBadge_cannotBeAssignedManually() {
      Colorway c = addPublishableColorway("KK3189");

      assertThatThrownBy(() -> c.addBadge(Badge.NEW)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void removeBadge() {
      Colorway c = addPublishableColorway("KK3189");
      c.addBadge(Badge.BEST_SELLER);

      c.removeBadge(Badge.BEST_SELLER);

      assertThat(c.badges()).isEmpty();
    }
  }

  /** Edge cases found by mutation testing (QA-01). */
  @Nested
  class Lookup {
    @Test
    void blankName_isRejected() {
      assertThatThrownBy(
              () ->
                  Product.draft(
                      ProductId.newId(),
                      "  ",
                      ProductLine.ORIGINALS,
                      Gender.MEN,
                      java.util.UUID.randomUUID()))
          .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void exposesAttributes_andFindsColorwayByCode() {
      ProductId id = ProductId.newId();
      java.util.UUID category = java.util.UUID.randomUUID();
      Product p = Product.draft(id, "Samba", ProductLine.ORIGINALS, Gender.MEN, category);
      p.addColorway(new ArticleCode("AAA111"), "White", java.util.Set.of("white"), usd(100));
      Colorway black =
          p.addColorway(new ArticleCode("BBB222"), "Black", java.util.Set.of("black"), usd(100));

      assertThat(p.id()).isEqualTo(id);
      assertThat(p.name()).isEqualTo("Samba");
      assertThat(p.line()).isEqualTo(ProductLine.ORIGINALS);
      assertThat(p.gender()).isEqualTo(Gender.MEN);
      assertThat(p.categoryId()).isEqualTo(category);
      assertThat(p.colorway(new ArticleCode("BBB222"))).containsSame(black);
      assertThat(p.colorway(new ArticleCode("CCC333"))).isEmpty();
      assertThat(black.colorName()).isEqualTo("Black");
      assertThat(black.listPrice()).isEqualTo(usd(100));
    }
  }
}
