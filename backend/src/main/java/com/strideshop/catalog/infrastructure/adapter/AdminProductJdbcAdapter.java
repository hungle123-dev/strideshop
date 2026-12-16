package com.strideshop.catalog.infrastructure.adapter;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

import com.strideshop.catalog.application.dto.AdminProductFilter;
import com.strideshop.catalog.application.dto.AdminProductSummaryView;
import com.strideshop.catalog.application.dto.ProductLastEdit;
import com.strideshop.catalog.application.port.driven.AdminProductReadPort;
import com.strideshop.catalog.domain.model.Gender;
import com.strideshop.catalog.domain.model.ProductLine;
import com.strideshop.catalog.domain.model.ProductStatus;
import com.strideshop.common.domain.util.StringUtils;

import lombok.RequiredArgsConstructor;

/** Danh sách sản phẩm cho admin bằng một câu SQL cho cả trang (ADM-01). */
@Component
@RequiredArgsConstructor
public class AdminProductJdbcAdapter implements AdminProductReadPort {

    private static final String SELECT =
            """
            SELECT p.id, p.slug, p.name, p.line, p.gender, p.category_id, p.status, p.updated_at,
                   (SELECT count(*) FROM catalog.colorway c WHERE c.product_id = p.id)
                     AS colorway_count,
                   (SELECT i.url FROM catalog.colorway c
                      JOIN catalog.colorway_image i ON i.colorway_id = c.id AND i.position = 0
                     WHERE c.product_id = p.id
                     ORDER BY c.sort_order LIMIT 1) AS image_url
            FROM catalog.product p
            """;

    /** {@code id} chỉ để hai sản phẩm sửa cùng lúc luôn ra cùng thứ tự giữa các trang. */
    private static final String PAGE =
            " ORDER BY p.updated_at DESC, p.id LIMIT :limit OFFSET :offset";

    private final JdbcClient jdbc;

    @Override
    public List<AdminProductSummaryView> findPage(
            AdminProductFilter filter, long offset, int limit) {
        Map<String, Object> params = new HashMap<>();
        String where = where(filter, params);
        params.put("limit", limit);
        params.put("offset", offset);
        return jdbc.sql(SELECT + where + PAGE)
                .params(params)
                .query(AdminProductJdbcAdapter::toSummary)
                .list();
    }

    @Override
    public long count(AdminProductFilter filter) {
        Map<String, Object> params = new HashMap<>();
        String where = where(filter, params);
        return jdbc.sql("SELECT count(*) FROM catalog.product p" + where)
                .params(params)
                .query(Long.class)
                .single();
    }

    @Override
    public Optional<ProductLastEdit> findLastEdit(UUID productId) {
        return jdbc.sql("SELECT updated_by, updated_at FROM catalog.product WHERE id = :id")
                .param("id", productId)
                .query(
                        (rs, row) ->
                                new ProductLastEdit(
                                        rs.getObject("updated_by", UUID.class),
                                        rs.getTimestamp("updated_at").toInstant()))
                .optional();
    }

    @Override
    public List<UUID> findSkuIds(UUID productId) {
        return jdbc.sql(
                        """
                        SELECT s.id
                        FROM catalog.sku s JOIN catalog.colorway c ON c.id = s.colorway_id
                        WHERE c.product_id = :id
                        """)
                .param("id", productId)
                .query(UUID.class)
                .list();
    }

    private static String where(AdminProductFilter filter, Map<String, Object> params) {
        List<String> conditions = new ArrayList<>();
        if (filter.status() != null) {
            conditions.add("p.status = :status");
            params.put("status", filter.status().name());
        }
        String text = StringUtils.trimToNull(filter.text());
        if (text != null) {
            conditions.add(
                    """
                    (p.name ILIKE '%' || :text || '%'
                     OR EXISTS (SELECT 1 FROM catalog.colorway c
                                 WHERE c.product_id = p.id AND c.code ILIKE :text || '%'))\
                    """);
            // % và _ khách gõ là ký tự thường, không phải ký tự đại diện của LIKE
            params.put("text", text.replaceAll("([\\\\%_])", "\\\\$1"));
        }
        return conditions.isEmpty() ? "" : " WHERE " + String.join(" AND ", conditions);
    }

    private static AdminProductSummaryView toSummary(ResultSet rs, int row) throws SQLException {
        return new AdminProductSummaryView(
                rs.getObject("id", UUID.class),
                rs.getString("slug"),
                rs.getString("name"),
                ProductLine.valueOf(rs.getString("line")),
                Gender.valueOf(rs.getString("gender")),
                rs.getObject("category_id", UUID.class),
                ProductStatus.valueOf(rs.getString("status")),
                rs.getInt("colorway_count"),
                rs.getString("image_url"),
                rs.getTimestamp("updated_at").toInstant());
    }
}
