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
import java.util.stream.IntStream;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import com.strideshop.catalog.domain.exception.CatalogSkuNotFoundException;
import com.strideshop.catalog.domain.exception.ColorwayNotFoundException;
import com.strideshop.catalog.domain.exception.ColorwayNotReadyException;
import com.strideshop.catalog.domain.exception.DuplicateColorwayException;
import com.strideshop.catalog.domain.exception.DuplicateSizeException;
import com.strideshop.catalog.domain.exception.InvalidImageException;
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
        Colorway colorway =
                product.addColorway(code, "Midnight Black", Set.of("black"), usd(15000));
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
                            () -> Product.draft(" ", ProductLine.HERITAGE, Gender.MEN, CATEGORY_ID))
                    .isInstanceOf(IllegalArgumentException.class);
        }

        @Test
        void draft_rejectsNameWithoutLettersOrDigits() {
            assertThatThrownBy(
                            () ->
                                    Product.draft(
                                            "!!!", ProductLine.HERITAGE, Gender.MEN, CATEGORY_ID))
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
                    product.addColorway("TC3189", "Midnight Black", Set.of("black"), usd(15000));

            assertThat(product.getColorways()).containsExactly(colorway);
            assertThat(product.findColorway("TC3189")).containsSame(colorway);
            assertThat(product.findColorway("NOPE01")).isEmpty();
            assertThat(colorway.getColorName()).isEqualTo("Midnight Black");
            assertThat(colorway.getColorFamilies()).containsExactly("black");
            assertThat(colorway.getListPrice()).isEqualTo(usd(15000));
        }

        @Test
        void addColorway_rejectsDuplicateCode() {
            product.addColorway("TC3189", "Black", Set.of("black"), usd(15000));

            assertThatThrownBy(
                            () ->
                                    product.addColorway(
                                            "TC3189", "White", Set.of("white"), usd(15000)))
                    .isInstanceOf(DuplicateColorwayException.class)
                    .hasFieldOrPropertyWithValue("code", "DUPLICATE_COLORWAY");
        }

        @Test
        void addColorway_needsAtLeastOneColorFamily() {
            assertThatThrownBy(() -> product.addColorway("TC3189", "Black", Set.of(), usd(15000)))
                    .isInstanceOf(InvalidProductException.class);
        }

        @Test
        void addColorway_rejectsBadArticleCode() {
            for (String code : List.of("", "tc3189", "KK 3189", "K")) {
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
            addPublishableColorway("TC3189");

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
            Colorway colorway = product.addColorway("TC3189", "Black", Set.of("black"), usd(15000));
            colorway.addSku(new Size("42", 420));

            assertThatThrownBy(() -> product.publish(NOW))
                    .isInstanceOf(ProductNotPublishableException.class);
        }

        @Test
        void publish_withColorwayMissingSku_isRejected() {
            Colorway colorway = product.addColorway("TC3189", "Black", Set.of("black"), usd(15000));
            colorway.addImage("https://cdn.example/1.webp");

            assertThatThrownBy(() -> product.publish(NOW))
                    .isInstanceOf(ProductNotPublishableException.class);
        }

        @Test
        void republish_keepsFirstReleaseDate() {
            addPublishableColorway("TC3189");
            product.publish(NOW);
            product.archive();

            product.publish(NOW.plus(Duration.ofDays(5)));

            assertThat(product.getReleasedAt()).isEqualTo(NOW);
        }

        @Test
        void archive_setsArchived() {
            addPublishableColorway("TC3189");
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
            Colorway colorway = addPublishableColorway("TC3189");
            product.publish(NOW);

            assertThat(product.badgesOf(colorway, NOW.plus(Duration.ofDays(29))))
                    .contains(Badge.NEW);
            assertThat(product.badgesOf(colorway, NOW.plus(Duration.ofDays(30))))
                    .doesNotContain(Badge.NEW);
        }

        @Test
        void draftProduct_isNeverNew() {
            Colorway colorway = addPublishableColorway("TC3189");

            assertThat(product.isNew(NOW)).isFalse();
            assertThat(product.badgesOf(colorway, NOW)).isEmpty();
        }

        @Test
        void manualBadges_areCombinedWithNew() {
            Colorway colorway = addPublishableColorway("TC3189");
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
                        .code("TC3189")
                        .colorName("Black")
                        .colorFamilies(Set.of("black"))
                        .listPrice(usd(15000))
                        .build();

        Product stored =
                Product.builder()
                        .id(id)
                        .slug("mesa-classic")
                        .name("Mesa Classic")
                        .description("Classic court shoe.")
                        .line(ProductLine.HERITAGE)
                        .gender(Gender.UNISEX)
                        .categoryId(CATEGORY_ID)
                        .attributes(Map.of("sport", "lifestyle"))
                        .promotionExcluded(true)
                        .status(ProductStatus.PUBLISHED)
                        .releasedAt(NOW)
                        .colorways(List.of(colorway))
                        .build();

        assertThat(stored.getId()).isEqualTo(id);
        assertThat(stored.getDescription()).isEqualTo("Classic court shoe.");
        assertThat(stored.getAttributes()).containsEntry("sport", "lifestyle");
        assertThat(stored.isPromotionExcluded()).isTrue();
        assertThat(stored.findColorway("TC3189")).containsSame(colorway);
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

    /** ADM-01: what an admin changes after the product exists. */
    @Nested
    class AdminEdits {

        private static ColorwayDetails details(String name, Badge... badges) {
            return new ColorwayDetails(name, Set.of("red"), usd(20000), usd(15000), Set.of(badges));
        }

        private static ProductDetails info(String name, Map<String, String> attributes) {
            return new ProductDetails(
                    name,
                    " Light. ",
                    ProductLine.SPORTSWEAR,
                    Gender.KIDS,
                    UUID.randomUUID(),
                    attributes,
                    true);
        }

        @Test
        void draftFromDetails_takesThemAll() {
            ProductDetails info = info("Nova Dash", Map.of("sport", "running"));

            Product nova = Product.draft(info);

            assertThat(nova.getSlug()).isEqualTo("nova-dash");
            assertThat(nova.getStatus()).isEqualTo(ProductStatus.DRAFT);
            assertThat(nova.getDescription()).isEqualTo("Light.");
            assertThat(nova.getLine()).isEqualTo(ProductLine.SPORTSWEAR);
            assertThat(nova.getGender()).isEqualTo(Gender.KIDS);
            assertThat(nova.getCategoryId()).isEqualTo(info.categoryId());
            assertThat(nova.getAttributes()).containsExactly(Map.entry("sport", "running"));
            assertThat(nova.isPromotionExcluded()).isTrue();
        }

        @Test
        void edit_replacesEverything_butKeepsTheSlug() {
            product.setAttribute("bestFor", "road");
            String slug = product.getSlug();
            ProductDetails info = info(" Evo Runner 3 ", Map.of("sport", "trail"));

            product.edit(info);

            assertThat(product.getName()).isEqualTo("Evo Runner 3");
            assertThat(product.getSlug()).isEqualTo(slug);
            assertThat(product.getAttributes()).containsExactly(Map.entry("sport", "trail"));
            assertThat(product.getLine()).isEqualTo(ProductLine.SPORTSWEAR);
            assertThat(product.getGender()).isEqualTo(Gender.KIDS);
            assertThat(product.getCategoryId()).isEqualTo(info.categoryId());
        }

        @Test
        void newColorway_isVisibleInADraft_hiddenWhileTheProductIsOnSale() {
            Colorway first = product.addColorway("TC0001", details("Red", Badge.TRENDING));
            assertThat(first.isHidden()).isFalse();
            assertThat(first.getSalePrice()).isEqualTo(usd(15000));
            assertThat(first.getBadges()).containsExactly(Badge.TRENDING);
            first.addImage("https://cdn.example/1.webp");
            first.addSku(new Size("42", 420));
            product.publish(NOW);

            assertThat(product.addColorway("TC0002", details("Blue")).isHidden()).isTrue();
        }

        @Test
        void editColorway_replacesColorPriceBadges() {
            Colorway colorway = addPublishableColorway("TC3189");
            colorway.addBadge(Badge.BEST_SELLER);

            product.editColorway(colorway.getId(), details(" Red ", Badge.TRENDING), true);

            assertThat(colorway.getCode()).isEqualTo("TC3189");
            assertThat(colorway.getColorName()).isEqualTo("Red");
            assertThat(colorway.getColorFamilies()).containsExactly("red");
            assertThat(colorway.getListPrice()).isEqualTo(usd(20000));
            assertThat(colorway.getSalePrice()).isEqualTo(usd(15000));
            assertThat(colorway.getBadges()).containsExactly(Badge.TRENDING);
            assertThat(colorway.isHidden()).isTrue();
        }

        @Test
        void showingAColorwayOnSale_needsImageAndVisibleSize() {
            addPublishableColorway("TC3189");
            product.publish(NOW);
            Colorway late = product.addColorway("TC0002", details("Blue"));

            assertNotReady(late);
            late.addImage("https://cdn.example/2.webp");
            assertNotReady(late);
            Sku size = product.addSku(late.getId(), new Size("42", 420));
            product.changeSkuVisibility(size.getId(), true);
            assertNotReady(late);
            product.changeSkuVisibility(size.getId(), false);

            product.editColorway(late.getId(), details("Blue"), false);

            assertThat(late.isHidden()).isFalse();
        }

        private void assertNotReady(Colorway colorway) {
            assertThatThrownBy(() -> product.editColorway(colorway.getId(), details("Blue"), false))
                    .isInstanceOf(ColorwayNotReadyException.class)
                    .hasFieldOrPropertyWithValue("code", "COLORWAY_NOT_READY");
            assertThat(colorway.isHidden()).isTrue();
        }

        @Test
        void showingAnIncompleteColorway_isFineWhileDrafting() {
            Colorway colorway = product.addColorway("TC0001", details("Red"));
            product.editColorway(colorway.getId(), details("Red"), true);

            product.editColorway(colorway.getId(), details("Red"), false);

            assertThat(colorway.isHidden()).isFalse();
        }

        /** A price can be corrected on a colorway already shown, whatever it lacks. */
        @Test
        void editingAVisibleColorway_doesNotAskForSizesAgain() {
            Colorway colorway = addPublishableColorway("TC3189");
            product.publish(NOW);
            product.changeSkuVisibility(colorway.getSkus().getFirst().getId(), true);

            product.editColorway(colorway.getId(), details("Red"), false);

            assertThat(colorway.getListPrice()).isEqualTo(usd(20000));
        }

        @Test
        void publish_refusesAVisibleIncompleteColorway_butNotAHiddenOne() {
            addPublishableColorway("TC3189");
            Colorway empty = product.addColorway("TC0001", details("Red"));

            assertThatThrownBy(() -> product.publish(NOW))
                    .isInstanceOf(ColorwayNotReadyException.class)
                    .hasMessageContaining("TC0001");
            assertThat(product.getStatus()).isEqualTo(ProductStatus.DRAFT);

            product.editColorway(empty.getId(), details("Red"), true);
            product.publish(NOW);
            assertThat(product.getStatus()).isEqualTo(ProductStatus.PUBLISHED);
        }

        @Test
        void publish_doesNotCountHiddenColorways() {
            Colorway only = addPublishableColorway("TC3189");
            product.editColorway(only.getId(), details("Red"), true);

            assertThatThrownBy(() -> product.publish(NOW))
                    .isInstanceOf(ProductNotPublishableException.class);
        }

        @Test
        void changeImages_replacesTheWholeListInOrder() {
            Colorway colorway = addPublishableColorway("TC3189");

            product.changeColorwayImages(colorway.getId(), List.of("/b", "/a"));

            assertThat(colorway.getImages()).containsExactly("/b", "/a");
        }

        @Test
        void changeImages_takesTenAtMost_eachOnce() {
            Colorway colorway = addPublishableColorway("TC3189");
            List<String> before = List.copyOf(colorway.getImages());
            List<String> ten = IntStream.range(0, 10).mapToObj(n -> "/" + n).toList();
            List<String> eleven = IntStream.range(0, 11).mapToObj(n -> "/" + n).toList();

            for (List<String> refused : List.of(eleven, List.of("/a", "/b", "/a"))) {
                assertThatThrownBy(() -> product.changeColorwayImages(colorway.getId(), refused))
                        .isInstanceOf(InvalidImageException.class);
                assertThat(colorway.getImages()).isEqualTo(before);
            }
            product.changeColorwayImages(colorway.getId(), ten);
            assertThat(colorway.getImages()).hasSize(10);
        }

        @Test
        void lastImageStays_whileCustomersSeeTheColorway() {
            Colorway colorway = addPublishableColorway("TC3189");
            product.publish(NOW);

            assertThatThrownBy(() -> product.changeColorwayImages(colorway.getId(), List.of()))
                    .isInstanceOf(ColorwayNotReadyException.class);
            assertThat(colorway.getImages()).isNotEmpty();

            product.editColorway(colorway.getId(), details("Red"), true);
            product.changeColorwayImages(colorway.getId(), List.of());
            assertThat(colorway.getImages()).isEmpty();
        }

        @Test
        void draft_mayLoseAllItsImages() {
            Colorway colorway = addPublishableColorway("TC3189");

            product.changeColorwayImages(colorway.getId(), List.of());

            assertThat(colorway.getImages()).isEmpty();
        }

        @Test
        void sizesWithTheSameSkuCode_areDuplicates() {
            Colorway colorway = product.addColorway("TC0001", details("Red"));
            product.addSku(colorway.getId(), new Size("40 2/3", 407));

            assertThatThrownBy(() -> product.addSku(colorway.getId(), new Size("40_2_3", 407)))
                    .isInstanceOf(DuplicateSizeException.class);
        }

        @Test
        void unknownColorwayOrSku_isNotFound() {
            UUID unknown = UUID.randomUUID();

            assertThatThrownBy(() -> product.editColorway(unknown, details("Red"), false))
                    .isInstanceOf(ColorwayNotFoundException.class)
                    .hasFieldOrPropertyWithValue("code", "COLORWAY_NOT_FOUND");
            assertThatThrownBy(() -> product.changeSkuVisibility(unknown, true))
                    .isInstanceOf(CatalogSkuNotFoundException.class)
                    .hasFieldOrPropertyWithValue("code", "SKU_NOT_FOUND");
        }
    }
}
