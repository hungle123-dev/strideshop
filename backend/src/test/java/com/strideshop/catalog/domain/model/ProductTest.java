package com.strideshop.catalog.domain.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Duration;
import java.time.Instant;
import java.util.Currency;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import com.strideshop.catalog.domain.exception.DuplicateColorwayException;
import com.strideshop.catalog.domain.exception.InvalidProductException;
import com.strideshop.catalog.domain.exception.ProductNotPublishableException;
import com.strideshop.common.domain.model.Money;

class ProductTest {

    private static final Currency USD = Currency.getInstance("USD");
    private static final Instant NOW = Instant.parse("2026-12-10T00:00:00Z");
    private static final UUID CATEGORY_ID = UUID.randomUUID();

    private Product product;

    @BeforeEach
    void setUp() {
        product = Product.draft("Evo Runner 2", ProductLine.PERFORMANCE, Gender.MEN, CATEGORY_ID);
    }

    private static Money usd(long cents) {
        return Money.ofMinor(cents, USD);
    }

    private Colorway addPublishableColorway(String code) {
        Colorway colorway = product.addColorway(code, "Core Black", Set.of("black"), usd(15000));
        colorway.addImage("https://cdn.example/" + code + "/1.webp");
        colorway.addSku(new Size("42", 420));
        return colorway;
    }

    @Nested
    class Draft {

        @Test
        void draft_startsAsDraft_withSlugFromName() {
            assertThat(product.getId()).isNotNull();
            assertThat(product.getName()).isEqualTo("Evo Runner 2");
            assertThat(product.getSlug()).isEqualTo("evo-runner-2");
            assertThat(product.getLine()).isEqualTo(ProductLine.PERFORMANCE);
            assertThat(product.getGender()).isEqualTo(Gender.MEN);
            assertThat(product.getCategoryId()).isEqualTo(CATEGORY_ID);
            assertThat(product.getStatus()).isEqualTo(ProductStatus.DRAFT);
            assertThat(product.getReleasedAt()).isNull();
            assertThat(product.getColorways()).isEmpty();
        }

        @Test
        void draft_rejectsBlankName() {
            assertThatThrownBy(
                            () ->
                                    Product.draft(
                                            " ", ProductLine.ORIGINALS, Gender.MEN, CATEGORY_ID))
                    .isInstanceOf(IllegalArgumentException.class);
        }

        @Test
        void draft_rejectsNameWithoutLettersOrDigits() {
            assertThatThrownBy(
                            () ->
                                    Product.draft(
                                            "!!!", ProductLine.ORIGINALS, Gender.MEN, CATEGORY_ID))
                    .isInstanceOf(InvalidProductException.class);
        }

        @Test
        void attributes_areReadOnlyFromOutside() {
            product.setAttribute("sport", "running");

            assertThat(product.getAttributes()).containsEntry("sport", "running");
            assertThatThrownBy(() -> product.getAttributes().put("x", "y"))
                    .isInstanceOf(UnsupportedOperationException.class);
        }

        @Test
        void excludeFromPromotions_setsFlag() {
            assertThat(product.isPromotionExcluded()).isFalse();

            product.excludeFromPromotions();

            assertThat(product.isPromotionExcluded()).isTrue();
        }

        @Test
        void describe_stripsText() {
            assertThat(product.getDescription()).isNull();

            product.describe("  Lightweight road runner.  ");

            assertThat(product.getDescription()).isEqualTo("Lightweight road runner.");
        }

        @Test
        void describe_withBlankText_clearsDescription() {
            product.describe("Lightweight road runner.");

            product.describe("   ");

            assertThat(product.getDescription()).isNull();
        }
    }

    @Nested
    class Colorways {

        @Test
        void addColorway_isFoundByCode() {
            Colorway colorway =
                    product.addColorway("KK3189", "Core Black", Set.of("black"), usd(15000));

            assertThat(product.getColorways()).containsExactly(colorway);
            assertThat(product.findColorway("KK3189")).containsSame(colorway);
            assertThat(product.findColorway("NOPE01")).isEmpty();
            assertThat(colorway.getColorName()).isEqualTo("Core Black");
            assertThat(colorway.getColorFamilies()).containsExactly("black");
            assertThat(colorway.getListPrice()).isEqualTo(usd(15000));
        }

        @Test
        void addColorway_rejectsDuplicateCode() {
            product.addColorway("KK3189", "Black", Set.of("black"), usd(15000));

            assertThatThrownBy(
                            () ->
                                    product.addColorway(
                                            "KK3189", "White", Set.of("white"), usd(15000)))
                    .isInstanceOf(DuplicateColorwayException.class)
                    .hasFieldOrPropertyWithValue("code", "DUPLICATE_COLORWAY");
        }

        @Test
        void addColorway_needsAtLeastOneColorFamily() {
            assertThatThrownBy(() -> product.addColorway("KK3189", "Black", Set.of(), usd(15000)))
                    .isInstanceOf(InvalidProductException.class);
        }

        @Test
        void addColorway_rejectsBadArticleCode() {
            for (String code : List.of("", "kk3189", "KK 3189", "K")) {
                assertThatThrownBy(
                                () ->
                                        product.addColorway(
                                                code, "Black", Set.of("black"), usd(15000)))
                        .as(code)
                        .isInstanceOf(InvalidProductException.class);
            }
        }
    }

    @Nested
    class Publishing {

        @Test
        void publish_withCompleteColorway_setsPublishedAndReleaseDate() {
            addPublishableColorway("KK3189");

            product.publish(NOW);

            assertThat(product.getStatus()).isEqualTo(ProductStatus.PUBLISHED);
            assertThat(product.getReleasedAt()).isEqualTo(NOW);
        }

        @Test
        void publish_withoutColorway_isRejected() {
            assertThatThrownBy(() -> product.publish(NOW))
                    .isInstanceOf(ProductNotPublishableException.class)
                    .hasFieldOrPropertyWithValue("code", "PRODUCT_NOT_PUBLISHABLE");
        }

        @Test
        void publish_withColorwayMissingImage_isRejected() {
            Colorway colorway = product.addColorway("KK3189", "Black", Set.of("black"), usd(15000));
            colorway.addSku(new Size("42", 420));

            assertThatThrownBy(() -> product.publish(NOW))
                    .isInstanceOf(ProductNotPublishableException.class);
        }

        @Test
        void publish_withColorwayMissingSku_isRejected() {
            Colorway colorway = product.addColorway("KK3189", "Black", Set.of("black"), usd(15000));
            colorway.addImage("https://cdn.example/1.webp");

            assertThatThrownBy(() -> product.publish(NOW))
                    .isInstanceOf(ProductNotPublishableException.class);
        }

        @Test
        void republish_keepsFirstReleaseDate() {
            addPublishableColorway("KK3189");
            product.publish(NOW);
            product.archive();

            product.publish(NOW.plus(Duration.ofDays(5)));

            assertThat(product.getReleasedAt()).isEqualTo(NOW);
        }

        @Test
        void archive_setsArchived() {
            addPublishableColorway("KK3189");
            product.publish(NOW);

            product.archive();

            assertThat(product.getStatus()).isEqualTo(ProductStatus.ARCHIVED);
        }
    }

    @Nested
    class Badges {

        // FR-CAT-07: badge NEW hiện 30 ngày sau ngày phát hành
        @Test
        void newBadge_lasts30Days() {
            Colorway colorway = addPublishableColorway("KK3189");
            product.publish(NOW);

            assertThat(product.badgesOf(colorway, NOW.plus(Duration.ofDays(29))))
                    .contains(Badge.NEW);
            assertThat(product.badgesOf(colorway, NOW.plus(Duration.ofDays(30))))
                    .doesNotContain(Badge.NEW);
        }

        @Test
        void draftProduct_isNeverNew() {
            Colorway colorway = addPublishableColorway("KK3189");

            assertThat(product.isNew(NOW)).isFalse();
            assertThat(product.badgesOf(colorway, NOW)).isEmpty();
        }

        @Test
        void manualBadges_areCombinedWithNew() {
            Colorway colorway = addPublishableColorway("KK3189");
            colorway.addBadge(Badge.BEST_SELLER);
            product.publish(NOW);

            assertThat(product.badgesOf(colorway, NOW))
                    .containsExactlyInAnyOrder(Badge.NEW, Badge.BEST_SELLER);
        }
    }

    @Test
    void builder_rebuildsStoredProduct() {
        UUID id = UUID.randomUUID();
        Colorway colorway =
                Colorway.builder()
                        .code("KK3189")
                        .colorName("Black")
                        .colorFamilies(Set.of("black"))
                        .listPrice(usd(15000))
                        .build();

        Product stored =
                Product.builder()
                        .id(id)
                        .slug("samba-og")
                        .name("Samba OG")
                        .description("Since 1950.")
                        .line(ProductLine.ORIGINALS)
                        .gender(Gender.UNISEX)
                        .categoryId(CATEGORY_ID)
                        .attributes(Map.of("sport", "lifestyle"))
                        .promotionExcluded(true)
                        .status(ProductStatus.PUBLISHED)
                        .releasedAt(NOW)
                        .colorways(List.of(colorway))
                        .build();

        assertThat(stored.getId()).isEqualTo(id);
        assertThat(stored.getDescription()).isEqualTo("Since 1950.");
        assertThat(stored.getAttributes()).containsEntry("sport", "lifestyle");
        assertThat(stored.isPromotionExcluded()).isTrue();
        assertThat(stored.findColorway("KK3189")).containsSame(colorway);
        assertThat(stored.isNew(NOW)).isTrue();
    }

    @Test
    void equality_isById() {
        Product other =
                Product.draft("Evo Runner 2", ProductLine.PERFORMANCE, Gender.MEN, CATEGORY_ID);
        Product sameId = Product.builder().id(product.getId()).build();

        assertThat(product).isEqualTo(sameId).hasSameHashCodeAs(sameId);
        assertThat(product).isNotEqualTo(other).isNotEqualTo(null).isNotEqualTo("x");
        assertThat(Product.builder().build()).isNotEqualTo(Product.builder().build());
        assertThat(Product.builder().build().hashCode()).isZero();
    }
}
