package com.strideshop.catalog.infrastructure.adapter;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.Currency;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;
import java.util.stream.Collectors;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;

import com.strideshop.catalog.domain.model.Badge;
import com.strideshop.catalog.domain.model.Category;
import com.strideshop.catalog.domain.model.Colorway;
import com.strideshop.catalog.domain.model.Gender;
import com.strideshop.catalog.domain.model.Product;
import com.strideshop.catalog.domain.model.ProductLine;
import com.strideshop.catalog.domain.model.Size;
import com.strideshop.common.domain.model.Money;
import com.strideshop.support.IntegrationTest;

/**
 * CAT-02: a full {@link Product} survives a round trip through PostgreSQL, and saving it again
 * writes only the rows that changed. Not {@code @Transactional}: every adapter call commits on its
 * own, like in production, and PostgreSQL's {@code xmin} (id of the transaction that last wrote a
 * row) shows which rows a save touched.
 */
@IntegrationTest
class ProductPersistenceAdapterIT {

    private static final Currency VND = Currency.getInstance("VND");
    private static final Instant RELEASED = Instant.parse("2026-12-01T08:00:00Z");

    @Autowired ProductPersistenceAdapter adapter;
    @Autowired CategoryPersistenceAdapter categories;
    @Autowired JdbcClient jdbc;

    private Product product;

    @BeforeEach
    void savedCategory() {
        Category men = categories.save(Category.root("Men", 1));
        Category shoes = categories.save(Category.childOf(men, "Shoes", 1));
        product = Product.draft("Mesa Classic", ProductLine.HERITAGE, Gender.UNISEX, shoes.getId());
        product.describe("Classic court shoe.");
        product.setAttribute("sport", "lifestyle");

        Colorway white =
                product.addColorway(
                        "TC75806", "Arctic White", Set.of("white", "black"), vnd(2_500_000));
        white.changePrice(vnd(2_500_000), vnd(2_000_000));
        white.addImage("https://cdn.example/tc75806/1.webp");
        white.addImage("https://cdn.example/tc75806/2.webp");
        white.addBadge(Badge.BEST_SELLER);
        white.addBadge(Badge.TRENDING);
        addSizes(white);

        Colorway black =
                product.addColorway("TC75807", "Midnight Black", Set.of("black"), vnd(2_600_000));
        black.addImage("https://cdn.example/tc75807/1.webp");
        addSizes(black);

        product.publish(RELEASED);
    }

    @AfterEach
    void cleanUp() {
        jdbc.sql("DELETE FROM catalog.product").update();
        jdbc.sql("DELETE FROM catalog.category").update();
    }

    @Test
    void save_thenFindBySlug_returnsEqualProduct() {
        adapter.save(product);

        assertThat(adapter.findBySlug("mesa-classic"))
                .get()
                .usingRecursiveComparison()
                .ignoringFields("domainEvents")
                .isEqualTo(product);
    }

    @Test
    void findById_andByColorwayCode_returnTheSameProduct() {
        adapter.save(product);

        assertThat(adapter.findById(product.getId())).get().isEqualTo(product);
        assertThat(adapter.findByColorwayCode("TC75807")).get().isEqualTo(product);
    }

    @Test
    void find_unknown_returnsEmpty() {
        assertThat(adapter.findBySlug("nope")).isEmpty();
        assertThat(adapter.findById(UUID.randomUUID())).isEmpty();
        assertThat(adapter.findByColorwayCode("ZZZZ99")).isEmpty();
    }

    @Test
    void save_keepsColorwayAndSizeOrder() {
        adapter.save(product);

        Product stored = adapter.findBySlug("mesa-classic").orElseThrow();

        assertThat(stored.getColorways())
                .extracting(Colorway::getCode)
                .containsExactly("TC75806", "TC75807");
        assertThat(stored.getColorways().getFirst().getSkus())
                .extracting(sku -> sku.getSize().label())
                .containsExactly("40", "40 2/3", "41");
    }

    @Test
    void resave_unchanged_writesNoRow() {
        adapter.save(product);
        Map<String, String> before = rowVersions();

        adapter.save(adapter.findBySlug("mesa-classic").orElseThrow());

        assertThat(rowVersions()).isEqualTo(before);
    }

    @Test
    void resave_afterPriceChange_updatesOnlyThatColorway() {
        adapter.save(product);
        Map<String, String> before = rowVersions();

        Product stored = adapter.findBySlug("mesa-classic").orElseThrow();
        stored.findColorway("TC75807").orElseThrow().changePrice(vnd(2_600_000), vnd(1_900_000));
        adapter.save(stored);

        Map<String, String> after = rowVersions();
        String changed = "colorway:TC75807";
        assertThat(after.get(changed)).isNotEqualTo(before.get(changed));
        after.remove(changed);
        before.remove(changed);
        assertThat(after).isEqualTo(before);
        assertThat(adapter.findBySlug("mesa-classic").orElseThrow().findColorway("TC75807"))
                .get()
                .extracting(Colorway::getSalePrice)
                .isEqualTo(vnd(1_900_000));
    }

    @Test
    void resave_withNewSizeAndBadge_insertsOnlyNewRows() {
        adapter.save(product);
        Map<String, String> before = rowVersions();

        Product stored = adapter.findBySlug("mesa-classic").orElseThrow();
        Colorway black = stored.findColorway("TC75807").orElseThrow();
        black.addSku(new Size("42", 420));
        black.addBadge(Badge.AWARD_WINNING);
        adapter.save(stored);

        Map<String, String> after = rowVersions();
        assertThat(after).containsAllEntriesOf(before);
        assertThat(after.keySet())
                .containsAll(before.keySet())
                .contains("sku:TC75807-42", "badge:TC75807:AWARD_WINNING")
                .hasSize(before.size() + 2);
    }

    @Test
    void resave_withoutBadge_deletesOnlyThatRow() {
        adapter.save(product);
        Map<String, String> before = rowVersions();

        Product stored = adapter.findBySlug("mesa-classic").orElseThrow();
        stored.findColorway("TC75806").orElseThrow().removeBadge(Badge.TRENDING);
        adapter.save(stored);

        before.remove("badge:TC75806:TRENDING");
        assertThat(rowVersions()).isEqualTo(before);
    }

    /** Every row of the product tree, keyed by a readable name, mapped to its {@code xmin}. */
    private Map<String, String> rowVersions() {
        return new TreeMap<>(
                jdbc
                        .sql(
                                """
                                SELECT 'product:' || slug AS k, xmin::text AS v FROM catalog.product
                                UNION ALL
                                SELECT 'colorway:' || code, xmin::text FROM catalog.colorway
                                UNION ALL
                                SELECT 'sku:' || code, xmin::text FROM catalog.sku
                                UNION ALL
                                SELECT 'image:' || c.code || ':' || i.position, i.xmin::text
                                FROM catalog.colorway_image i
                                JOIN catalog.colorway c ON c.id = i.colorway_id
                                UNION ALL
                                SELECT 'badge:' || c.code || ':' || b.badge, b.xmin::text
                                FROM catalog.colorway_badge b
                                JOIN catalog.colorway c ON c.id = b.colorway_id
                                """)
                        .query((rs, row) -> Map.entry(rs.getString("k"), rs.getString("v")))
                        .list()
                        .stream()
                        .collect(Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue)));
    }

    private static void addSizes(Colorway colorway) {
        colorway.addSku(new Size("41", 410));
        colorway.addSku(new Size("40", 400));
        colorway.addSku(new Size("40 2/3", 407));
    }

    private static Money vnd(long amount) {
        return Money.ofMinor(amount, VND);
    }
}
