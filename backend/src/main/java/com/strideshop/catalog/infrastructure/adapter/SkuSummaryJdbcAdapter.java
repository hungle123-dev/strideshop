package com.strideshop.catalog.infrastructure.adapter;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Collection;
import java.util.List;
import java.util.UUID;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

import com.strideshop.catalog.application.dto.SkuSummaryView;
import com.strideshop.catalog.application.port.driven.SkuSummaryReadPort;
import com.strideshop.common.application.dto.MoneyView;

import lombok.RequiredArgsConstructor;

/** Đọc tóm tắt SKU cho giỏ hàng và checkout bằng một câu SQL (docs/15 §4.5). */
@Component
@RequiredArgsConstructor
public class SkuSummaryJdbcAdapter implements SkuSummaryReadPort {

    private static final String FIND_PUBLISHED =
            """
            SELECT s.id, s.size_label, c.code, c.color_name,
                   c.list_price, c.sale_price, c.currency, p.slug, p.name,
                   p.category_id, p.promotion_excluded,
                   (SELECT i.url FROM catalog.colorway_image i
                     WHERE i.colorway_id = c.id AND i.position = 0) AS image_url
            FROM catalog.sku s
            JOIN catalog.colorway c ON c.id = s.colorway_id
            JOIN catalog.product p ON p.id = c.product_id
            WHERE s.id IN (:ids) AND p.status = 'PUBLISHED'
              AND NOT c.hidden AND NOT s.hidden
            """;

    private final JdbcClient jdbc;

    @Override
    public List<SkuSummaryView> findPublished(Collection<UUID> skuIds) {
        if (skuIds.isEmpty()) {
            return List.of();
        }
        return jdbc.sql(FIND_PUBLISHED).param("ids", skuIds).query(this::toView).list();
    }

    private SkuSummaryView toView(ResultSet rs, int row) throws SQLException {
        String currency = rs.getString("currency");
        Long sale = rs.getObject("sale_price", Long.class);
        return SkuSummaryView.builder()
                .skuId(rs.getObject("id", UUID.class))
                .productSlug(rs.getString("slug"))
                .productName(rs.getString("name"))
                .colorwayCode(rs.getString("code"))
                .colorName(rs.getString("color_name"))
                .sizeLabel(rs.getString("size_label"))
                .imageUrl(rs.getString("image_url"))
                .listPrice(new MoneyView(rs.getLong("list_price"), currency))
                .salePrice(sale == null ? null : new MoneyView(sale, currency))
                .categoryId(rs.getObject("category_id", UUID.class))
                .promotionExcluded(rs.getBoolean("promotion_excluded"))
                .build();
    }
}
