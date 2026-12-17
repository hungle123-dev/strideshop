package com.strideshop.catalog.application.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.Currency;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import jakarta.persistence.EntityManager;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.transaction.annotation.Transactional;

import com.strideshop.catalog.application.port.driving.RecordSalesUseCase;
import com.strideshop.catalog.domain.model.Category;
import com.strideshop.catalog.domain.model.Colorway;
import com.strideshop.catalog.domain.model.Gender;
import com.strideshop.catalog.domain.model.Product;
import com.strideshop.catalog.domain.model.ProductLine;
import com.strideshop.catalog.domain.model.Size;
import com.strideshop.catalog.infrastructure.adapter.CategoryPersistenceAdapter;
import com.strideshop.catalog.infrastructure.adapter.ProductPersistenceAdapter;
import com.strideshop.common.domain.model.Money;
import com.strideshop.support.IntegrationTest;

/** REV-06: what "best sellers" sorts by (FR-SRCH-03). */
@IntegrationTest
@Transactional
class RecordSalesServiceIT {

    @Autowired RecordSalesUseCase sales;
    @Autowired CategoryPersistenceAdapter categories;
    @Autowired ProductPersistenceAdapter products;
    @Autowired EntityManager entityManager;
    @Autowired JdbcClient jdbc;

    private UUID black42;
    private UUID black43;
    private UUID white42;

    @BeforeEach
    void twoColorways() {
        Category shoes = categories.save(Category.root("Shoes", 1));
        Product evo =
                Product.draft("Evo Runner", ProductLine.PERFORMANCE, Gender.MEN, shoes.getId());
        Colorway black = colorway(evo, "EVO1");
        black42 = black.addSku(new Size("42", 420)).getId();
        black43 = black.addSku(new Size("43", 430)).getId();
        white42 = colorway(evo, "EVO2").addSku(new Size("42", 420)).getId();
        evo.publish(Instant.parse("2026-01-01T00:00:00Z"));
        products.save(evo);
        entityManager.flush();
    }

    @Test
    void sizesOfOneColorway_addUp_andUnknownSkusAreIgnored() {
        sales.sold(Map.of(black42, 2, black43, 1, white42, 4, UUID.randomUUID(), 9));
        sales.sold(Map.of(black42, 1));

        assertThat(soldCount("EVO1")).isEqualTo(4);
        assertThat(soldCount("EVO2")).isEqualTo(4);
    }

    @Test
    void unsold_takesBack_butNeverBelowZero() {
        sales.sold(Map.of(black42, 3, white42, 1));

        sales.unsold(Map.of(black42, 1, white42, 2));

        assertThat(soldCount("EVO1")).isEqualTo(2);
        assertThat(soldCount("EVO2")).isZero();
    }

    @Test
    void nothingSold_changesNothing() {
        sales.sold(Map.of());

        assertThat(soldCount("EVO1")).isZero();
    }

    private static Colorway colorway(Product product, String code) {
        Colorway colorway =
                product.addColorway(
                        code,
                        "Color " + code,
                        Set.of("black"),
                        Money.ofMinor(900_000, Currency.getInstance("VND")));
        colorway.addImage("https://cdn.example/" + code + "/1.webp");
        return colorway;
    }

    private int soldCount(String code) {
        return jdbc.sql("SELECT sold_count FROM catalog.colorway WHERE code = ?")
                .param(code)
                .query(Integer.class)
                .single();
    }
}
