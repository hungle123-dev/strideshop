package com.strideshop.devseed.application.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

import com.strideshop.devseed.application.dto.SeedReport;
import com.strideshop.devseed.application.port.driving.SeedDevDataUseCase;
import com.strideshop.support.IntegrationTest;

/** CAT-07 seed on a small scale: valid against every V1/V2 constraint, repeatable, idempotent. */
@IntegrationTest
@Transactional
class DevDataSeedServiceIT {

    @Autowired JdbcTemplate jdbc;
    @Autowired SeedDevDataUseCase seeder;

    @Test
    void seed_fillsCatalogAndStock() {
        SeedReport report = seed();

        int colorways = count("catalog.colorway");
        assertThat(report.skipped()).isFalse();
        assertThat(report.colorways()).isEqualTo(colorways);
        assertThat(report.skus()).isEqualTo(colorways * 8);
        assertThat(count("catalog.product")).isEqualTo(40);
        assertThat(count("catalog.category")).isEqualTo(33);
        assertThat(colorways).isBetween(80, 160);
        assertThat(count("catalog.sku")).isEqualTo(colorways * 8);
        assertThat(count("inventory.stock_item")).isEqualTo(colorways * 8);
        assertThat(count("catalog.colorway_image")).isGreaterThanOrEqualTo(colorways * 2);
        assertThat(
                        jdbc.queryForObject(
                                "SELECT count(*) FROM catalog.product WHERE status = 'PUBLISHED'",
                                Integer.class))
                .isGreaterThan(30);
        assertThat(
                        jdbc.queryForObject(
                                "SELECT count(*) FROM catalog.colorway WHERE sale_price IS NOT"
                                        + " NULL",
                                Integer.class))
                .isPositive();
    }

    @Test
    void seed_imagesPointAtFrontendPlaceholders() {
        seed();

        List<String> urls =
                jdbc.queryForList("SELECT url FROM catalog.colorway_image", String.class);
        assertThat(urls)
                .isNotEmpty()
                .allMatch(
                        url ->
                                url.matches(
                                        "http://localhost:3000/seed-img/(shoe|apparel)/[a-z]+(-[a-z]+)?"
                                            + "/SX\\d{6}/\\d\\.svg"));
    }

    @Test
    void seed_sameSeed_sameCatalog() {
        seed();
        List<String> first = codesAndNames();
        jdbc.update("DELETE FROM inventory.stock_item");
        jdbc.update("DELETE FROM catalog.product");
        jdbc.update("DELETE FROM catalog.category");

        seed();

        assertThat(codesAndNames()).isEqualTo(first);
    }

    @Test
    void seed_onNonEmptyCatalog_doesNothing() {
        seed();
        int products = count("catalog.product");

        SeedReport again = seed();

        assertThat(again.skipped()).isTrue();
        assertThat(count("catalog.product")).isEqualTo(products);
    }

    private SeedReport seed() {
        return seeder.seed(40, 42L);
    }

    private int count(String table) {
        return jdbc.queryForObject("SELECT count(*) FROM " + table, Integer.class);
    }

    private List<String> codesAndNames() {
        return jdbc.queryForList(
                "SELECT c.code || ' ' || p.name || ' ' || c.list_price FROM catalog.colorway c"
                        + " JOIN catalog.product p ON p.id = c.product_id ORDER BY c.code",
                String.class);
    }
}
