package com.strideshop.devseed.infrastructure.adapter;

import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.List;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import com.strideshop.catalog.domain.model.Badge;
import com.strideshop.catalog.domain.model.Category;
import com.strideshop.catalog.domain.model.Colorway;
import com.strideshop.catalog.domain.model.Product;
import com.strideshop.catalog.domain.model.Sku;
import com.strideshop.devseed.application.dto.SeedProduct;
import com.strideshop.devseed.application.port.driven.SeedDatabasePort;

import lombok.RequiredArgsConstructor;

/**
 * Ghi seed bằng JDBC batch: nhanh hơn JPA nhiều lần (~36.000 SKU) và điền được cột JPA không map
 * ({@code sold_count}, {@code avg_rating}, {@code review_count}).
 */
@Component
@RequiredArgsConstructor
public class JdbcSeedDatabaseAdapter implements SeedDatabasePort {

    private final JdbcTemplate jdbc;

    @Override
    public int countProducts() {
        Integer count = jdbc.queryForObject("SELECT count(*) FROM catalog.product", Integer.class);
        return count == null ? 0 : count;
    }

    @Override
    public void insertCategories(List<Category> categories) {
        jdbc.batchUpdate(
                "INSERT INTO catalog.category (id, parent_id, slug, name, path, sort_order)"
                        + " VALUES (?, ?, ?, ?, ?, ?)",
                categories.stream()
                        .map(
                                c ->
                                        new Object[] {
                                            c.getId(),
                                            c.getParentId(),
                                            c.getSlug(),
                                            c.getName(),
                                            c.getPath(),
                                            c.getSortOrder()
                                        })
                        .toList());
    }

    @Override
    public void insertProducts(List<SeedProduct> seeds) {
        List<Object[]> products = new ArrayList<>();
        List<Object[]> colorways = new ArrayList<>();
        List<Object[]> images = new ArrayList<>();
        List<Object[]> badges = new ArrayList<>();
        List<Object[]> skus = new ArrayList<>();
        List<Object[]> stock = new ArrayList<>();
        for (SeedProduct seed : seeds) {
            Product p = seed.product();
            products.add(
                    new Object[] {
                        p.getId(),
                        p.getSlug(),
                        p.getName(),
                        p.getDescription(),
                        p.getLine().name(),
                        p.getGender().name(),
                        p.getCategoryId(),
                        "{\"sport\":\"" + p.getAttributes().get("sport") + "\"}",
                        seed.avgRating(),
                        seed.reviewCount(),
                        p.getStatus().name(),
                        p.getReleasedAt() == null ? null : Timestamp.from(p.getReleasedAt())
                    });
            int order = 0;
            for (Colorway c : p.getColorways()) {
                colorways.add(
                        new Object[] {
                            c.getId(),
                            p.getId(),
                            c.getCode(),
                            c.getColorName(),
                            c.getColorFamilies().stream().sorted().toArray(String[]::new),
                            c.getListPrice().amountMinor(),
                            c.getSalePrice() == null ? null : c.getSalePrice().amountMinor(),
                            seed.soldCountByColorway().get(c.getId()),
                            order++
                        });
                for (int n = 0; n < c.getImages().size(); n++) {
                    images.add(new Object[] {c.getId(), n, c.getImages().get(n)});
                }
                for (Badge b : c.getBadges()) {
                    badges.add(new Object[] {c.getId(), b.name()});
                }
                for (Sku s : c.getSkus()) {
                    skus.add(
                            new Object[] {
                                s.getId(),
                                c.getId(),
                                s.getCode(),
                                s.getSize().label(),
                                s.getSize().sortOrder()
                            });
                    stock.add(new Object[] {s.getId(), seed.onHandBySku().get(s.getId())});
                }
            }
        }
        jdbc.batchUpdate(
                "INSERT INTO catalog.product (id, slug, name, description, line, gender,"
                        + " category_id, attributes, avg_rating, review_count, status, released_at)"
                        + " VALUES (?, ?, ?, ?, ?, ?, ?, CAST(? AS jsonb), ?, ?, ?, ?)",
                products);
        jdbc.batchUpdate(
                "INSERT INTO catalog.colorway (id, product_id, code, color_name, color_families,"
                        + " list_price, sale_price, sold_count, sort_order)"
                        + " VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)",
                colorways);
        jdbc.batchUpdate(
                "INSERT INTO catalog.colorway_image (colorway_id, position, url) VALUES (?, ?, ?)",
                images);
        jdbc.batchUpdate(
                "INSERT INTO catalog.colorway_badge (colorway_id, badge) VALUES (?, ?)", badges);
        jdbc.batchUpdate(
                "INSERT INTO catalog.sku (id, colorway_id, code, size_label, size_order)"
                        + " VALUES (?, ?, ?, ?, ?)",
                skus);
        jdbc.batchUpdate("INSERT INTO inventory.stock_item (sku_id, on_hand) VALUES (?, ?)", stock);
    }
}
