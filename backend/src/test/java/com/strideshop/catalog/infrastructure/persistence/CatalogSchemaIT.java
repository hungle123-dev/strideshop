package com.strideshop.catalog.infrastructure.persistence;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.transaction.annotation.Transactional;

import com.strideshop.support.IntegrationTest;

/**
 * V1__catalog.sql (CAT-01): the schema accepts a valid product tree and its constraints reject the
 * data the domain rejects (FR-CAT-01..04). Each test runs in a transaction that is rolled back.
 */
@IntegrationTest
@Transactional
class CatalogSchemaIT {

    @Autowired JdbcClient jdbc;

    private final UUID categoryId = UUID.randomUUID();
    private final UUID productId = UUID.randomUUID();
    private final UUID colorwayId = UUID.randomUUID();

    @BeforeEach
    void validProductTree() {
        jdbc.sql(
                        "INSERT INTO catalog.category (id, slug, name, path) VALUES (?,"
                                + " 'men-shoes', 'Shoes', 'men/shoes')")
                .param(categoryId)
                .update();
        jdbc.sql(
                        "INSERT INTO catalog.product (id, slug, name, line, gender, category_id)"
                            + " VALUES (?, 'evo-runner-2', 'Evo Runner 2', 'PERFORMANCE', 'MEN',"
                            + " ?)")
                .params(productId, categoryId)
                .update();
        jdbc.sql(
                        "INSERT INTO catalog.colorway (id, product_id, code, color_name,"
                                + " color_families, list_price, sale_price) VALUES (?, ?, 'TC3189',"
                                + " 'Midnight Black', ARRAY['black'], 3500000, 2800000)")
                .params(colorwayId, productId)
                .update();
        jdbc.sql(
                        "INSERT INTO catalog.sku (id, colorway_id, code, size_label, size_order)"
                                + " VALUES (?, ?, 'TC3189-42', '42', 420)")
                .params(UUID.randomUUID(), colorwayId)
                .update();
        jdbc.sql("INSERT INTO catalog.colorway_image VALUES (?, 0, 'https://cdn.example/1.webp')")
                .param(colorwayId)
                .update();
        jdbc.sql("INSERT INTO catalog.colorway_badge VALUES (?, 'BEST_SELLER')")
                .param(colorwayId)
                .update();
    }

    @Test
    void migrationV1_isApplied() {
        String version =
                jdbc.sql(
                                "SELECT version FROM flyway_schema_history WHERE success ORDER BY"
                                        + " installed_rank LIMIT 1")
                        .query(String.class)
                        .single();
        assertThat(version).isEqualTo("1");
    }

    @Test
    void validProductTree_isStoredWithDefaults() {
        var row =
                jdbc.sql(
                                "SELECT status, currency, attributes::text FROM catalog.product p"
                                    + " JOIN catalog.colorway c ON c.product_id = p.id WHERE p.id ="
                                    + " ?")
                        .param(productId)
                        .query(
                                (rs, n) ->
                                        rs.getString(1)
                                                + "|"
                                                + rs.getString(2)
                                                + "|"
                                                + rs.getString(3))
                        .single();
        assertThat(row).isEqualTo("DRAFT|VND|{}");
    }

    @Test
    void deletingProduct_cascadesToColorwaysSkusImagesAndBadges() {
        jdbc.sql("DELETE FROM catalog.product WHERE id = ?").param(productId).update();

        for (String table : new String[] {"colorway", "sku", "colorway_image", "colorway_badge"}) {
            assertThat(jdbc.sql("SELECT count(*) FROM catalog." + table).query(Long.class).single())
                    .as(table)
                    .isZero();
        }
    }

    /** Each row breaks exactly one rule; the error must name the constraint that caught it. */
    @ParameterizedTest(name = "{0}")
    @CsvSource(
            delimiter = '|',
            value = {
                "ck_colorway_sale_price      | UPDATE catalog.colorway SET sale_price = list_price",
                "ck_colorway_list_price      | UPDATE catalog.colorway SET list_price = 0,"
                        + " sale_price = NULL",
                "ck_colorway_code_format     | UPDATE catalog.colorway SET code = 'tc3189'",
                "ck_colorway_color_families  | UPDATE catalog.colorway SET color_families = '{}'",
                "ck_colorway_badge           | INSERT INTO catalog.colorway_badge SELECT id, 'NEW'"
                        + " FROM catalog.colorway",
                "uk_sku_colorway_size        | INSERT INTO catalog.sku SELECT gen_random_uuid(),"
                        + " colorway_id, 'TC3189-42B', '42', 1 FROM catalog.sku",
                "uk_sku_code                 | INSERT INTO catalog.sku SELECT gen_random_uuid(),"
                        + " colorway_id, code, '43', 430 FROM catalog.sku",
                "ck_product_published_has_release | UPDATE catalog.product SET status ="
                        + " 'PUBLISHED'",
                "ck_product_slug_format      | UPDATE catalog.product SET slug = 'Evo Runner'",
                "ck_product_gender           | UPDATE catalog.product SET gender = 'GIRLS'",
                "ck_product_line             | UPDATE catalog.product SET line = 'ORIGINALS'",
                "ck_colorway_currency        | UPDATE catalog.colorway SET currency = 'USD'",
                "ck_product_attributes_object | UPDATE catalog.product SET attributes = '[]'",
                "ck_category_not_own_parent  | UPDATE catalog.category SET parent_id = id",
                "fk_product_category         | UPDATE catalog.product SET category_id ="
                        + " gen_random_uuid()",
            })
    void invalidData_isRejected(String constraint, String sql) {
        assertThatThrownBy(() -> jdbc.sql(sql).update())
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining(constraint);
    }

    @Test
    void publishedProductWithReleaseDate_isAccepted() {
        int updated =
                jdbc.sql(
                                "UPDATE catalog.product SET status = 'PUBLISHED', released_at ="
                                        + " now() WHERE id = ?")
                        .param(productId)
                        .update();
        assertThat(updated).isOne();
    }
}
