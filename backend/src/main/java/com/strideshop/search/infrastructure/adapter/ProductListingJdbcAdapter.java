package com.strideshop.search.infrastructure.adapter;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Currency;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

import com.strideshop.common.application.dto.MoneyView;
import com.strideshop.common.domain.model.Money;
import com.strideshop.search.application.dto.ProductCardView;
import com.strideshop.search.application.dto.ProductCardView.PriceView;
import com.strideshop.search.application.dto.ProductCardView.RatingView;
import com.strideshop.search.application.dto.ProductSearchCriteria;
import com.strideshop.search.application.dto.ProductSort;
import com.strideshop.search.application.dto.SearchTerms;
import com.strideshop.search.application.port.driven.ProductListingReadPort;

import lombok.RequiredArgsConstructor;

/**
 * PLP bằng SQL viết tay (ADR-0008): đọc {@code catalog.*} và {@code inventory.stock_item}, không
 * ghi. Mỗi điều kiện lọc chỉ được thêm khi người dùng chọn, giá trị luôn đi qua tham số (không nối
 * chuỗi giá trị vào SQL). Plan và index đo ở docs/perf/plp-query.md.
 *
 * <p>Tìm theo chữ (SRCH-02) thêm một điều kiện: hỏi chỉ mục của search phối màu nào khớp chữ. Mọi
 * bộ lọc khác vẫn đọc bảng gốc như cũ, nên sản phẩm vừa ẩn biến mất ngay và size vừa hết không còn
 * được lọc ra (ADR-0017).
 */
@Component
@RequiredArgsConstructor
public class ProductListingJdbcAdapter implements ProductListingReadPort {

    private static final String FROM =
            """
            FROM catalog.colorway c
            JOIN catalog.product p ON p.id = c.product_id
            """;

    private static final String SELECT =
            """
            SELECT c.code, p.slug, p.name, p.line, p.gender,
                   c.list_price, c.sale_price, c.currency,
                   (SELECT i.url FROM catalog.colorway_image i
                     WHERE i.colorway_id = c.id AND i.position = 0) AS image_url,
                   (SELECT i.url FROM catalog.colorway_image i
                     WHERE i.colorway_id = c.id AND i.position = 1) AS hover_image_url,
                   (SELECT count(*) FROM catalog.colorway o
                     WHERE o.product_id = p.id AND NOT o.hidden) AS color_count,
                   ARRAY(SELECT b.badge FROM catalog.colorway_badge b
                          WHERE b.colorway_id = c.id) AS badges,
                   p.released_at > :newSince AS is_new,
                   p.avg_rating, p.review_count,
                   NOT EXISTS (SELECT 1 FROM catalog.sku s
                               JOIN inventory.stock_item st ON st.sku_id = s.id
                               WHERE s.colorway_id = c.id
                                 AND NOT s.hidden
                                 AND st.on_hand - st.reserved > 0) AS sold_out
            """;

    private static final String PAGE_JOIN =
            """
            FROM page
            JOIN catalog.colorway c ON c.id = page.id
            JOIN catalog.product p ON p.id = c.product_id
            """;

    private final JdbcClient jdbc;

    /** Đọc cả lô trong một câu SQL. Mã đã ẩn không được trả về dù còn trong wishlist. */
    @Override
    public List<ProductCardView> findByCodes(List<String> codes, Instant newSince) {
        return jdbc.sql(
                        SELECT
                                + FROM
                                + "WHERE c.code IN (:codes) AND p.status = 'PUBLISHED' AND NOT"
                                + " c.hidden")
                .param("codes", codes)
                .param("newSince", Timestamp.from(newSince))
                .query(ProductListingJdbcAdapter::toCard)
                .list();
    }

    @Override
    public List<ProductCardView> findPage(
            ProductSearchCriteria criteria, SearchTerms terms, Instant newSince) {
        Map<String, Object> params = new HashMap<>();
        String where = where(criteria, terms, params);
        params.put("newSince", Timestamp.from(newSince));
        params.put("limit", criteria.pageSize());
        params.put("offset", criteria.offset());
        String orderBy = orderBy(criteria.sort());
        // Chọn id của trang trước, rồi mới tính ảnh, badge, sold_out cho đúng các dòng đó. Viết
        // gộp một tầng thì PostgreSQL dựng sold_out bằng cách quét mọi SKU + tồn kho (17 ms → 2,6
        // ms, docs/perf/plp-query.md).
        String sql =
                "WITH page AS (\nSELECT c.id\n"
                        + FROM
                        + where
                        + "ORDER BY "
                        + orderBy
                        + "\nLIMIT :limit OFFSET :offset)\n"
                        + SELECT
                        + PAGE_JOIN
                        + "ORDER BY "
                        + orderBy;
        return jdbc.sql(sql).params(params).query(ProductListingJdbcAdapter::toCard).list();
    }

    @Override
    public long count(ProductSearchCriteria criteria, SearchTerms terms) {
        Map<String, Object> params = new HashMap<>();
        String sql = "SELECT count(*)\n" + FROM + where(criteria, terms, params);
        return jdbc.sql(sql).params(params).query(Long.class).single();
    }

    private static String where(
            ProductSearchCriteria criteria, SearchTerms terms, Map<String, Object> params) {
        List<String> conditions = new ArrayList<>();
        conditions.add("p.status = 'PUBLISHED'");
        conditions.add("NOT c.hidden");
        if (!terms.isAny()) {
            conditions.add(
                    """
                    c.id IN (SELECT l.colorway_id FROM search.listing l
                             WHERE l.terms @@ to_tsquery('simple', :terms))\
                    """);
            params.put("terms", TsQuery.of(terms));
        }
        if (criteria.category() != null) {
            // Cả cây con theo materialized path: chính nó hoặc path bắt đầu bằng "<path>/".
            conditions.add(
                    """
                    p.category_id IN (
                      SELECT d.id FROM catalog.category d
                      JOIN catalog.category r ON r.slug = :category
                      WHERE d.path = r.path OR d.path LIKE r.path || '/%')\
                    """);
            params.put("category", criteria.category());
        }
        if (!criteria.genders().isEmpty()) {
            conditions.add("p.gender IN (:genders)");
            params.put("genders", criteria.genders());
        }
        if (!criteria.lines().isEmpty()) {
            conditions.add("p.line IN (:lines)");
            params.put("lines", criteria.lines());
        }
        if (!criteria.sports().isEmpty()) {
            conditions.add("p.attributes ->> 'sport' IN (:sports)");
            params.put("sports", criteria.sports());
        }
        if (!criteria.colors().isEmpty()) {
            // && = hai mảng có phần tử chung: OR giữa các màu được chọn.
            conditions.add("c.color_families && CAST(:colors AS text[])");
            params.put("colors", criteria.colors().toArray(String[]::new));
        }
        if (criteria.priceMin() != null) {
            conditions.add("COALESCE(c.sale_price, c.list_price) >= :priceMin");
            params.put("priceMin", criteria.priceMin());
        }
        if (criteria.priceMax() != null) {
            conditions.add("COALESCE(c.sale_price, c.list_price) <= :priceMax");
            params.put("priceMax", criteria.priceMax());
        }
        if (criteria.onSale()) {
            conditions.add("c.sale_price IS NOT NULL");
        }
        if (!criteria.sizes().isEmpty()) {
            // Lọc size để mua: chỉ size còn hàng (02 §5.2).
            conditions.add(
                    """
                    EXISTS (SELECT 1 FROM catalog.sku s
                            JOIN inventory.stock_item st ON st.sku_id = s.id
                            WHERE s.colorway_id = c.id
                              AND s.size_label IN (:sizes)
                              AND NOT s.hidden
                              AND st.on_hand - st.reserved > 0)\
                    """);
            params.put("sizes", criteria.sizes());
        }
        return "WHERE " + String.join("\n  AND ", conditions) + "\n";
    }

    /** Luôn kết thúc bằng {@code c.id} để thứ tự cố định giữa các trang. */
    private static String orderBy(ProductSort sort) {
        return switch (sort) {
            case PRICE_ASC -> "COALESCE(c.sale_price, c.list_price) ASC, c.id";
            case PRICE_DESC -> "COALESCE(c.sale_price, c.list_price) DESC, c.id";
            case NEWEST -> "p.released_at DESC, c.id";
            case TOP_SELLERS -> "c.sold_count DESC, c.id";
        };
    }

    private static ProductCardView toCard(ResultSet rs, int row) throws SQLException {
        Currency currency = Currency.getInstance(rs.getString("currency").strip());
        Money list = Money.ofMinor(rs.getLong("list_price"), currency);
        long saleAmount = rs.getLong("sale_price");
        Money sale = rs.wasNull() ? null : Money.ofMinor(saleAmount, currency);
        List<String> badges =
                new ArrayList<>(Arrays.asList((String[]) rs.getArray("badges").getArray()));
        if (rs.getBoolean("is_new")) {
            badges.add("NEW");
        }
        badges.sort(null);
        return new ProductCardView(
                rs.getString("code"),
                rs.getString("slug"),
                rs.getString("name"),
                rs.getString("line"),
                rs.getString("gender"),
                rs.getString("image_url"),
                rs.getString("hover_image_url"),
                new PriceView(
                        MoneyView.from(list),
                        MoneyView.from(sale),
                        sale == null ? null : sale.discountPercentFrom(list)),
                rs.getInt("color_count"),
                badges,
                new RatingView(rs.getBigDecimal("avg_rating"), rs.getInt("review_count")),
                rs.getBoolean("sold_out"));
    }
}
