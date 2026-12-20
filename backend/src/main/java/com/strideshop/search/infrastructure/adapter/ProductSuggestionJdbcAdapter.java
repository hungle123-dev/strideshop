package com.strideshop.search.infrastructure.adapter;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Currency;
import java.util.List;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

import com.strideshop.common.application.dto.MoneyView;
import com.strideshop.common.domain.model.Money;
import com.strideshop.search.application.dto.ProductCardView.PriceView;
import com.strideshop.search.application.dto.ProductSuggestionView;
import com.strideshop.search.application.port.driven.ProductSuggestionReadPort;

import lombok.RequiredArgsConstructor;

/**
 * Gợi ý khi gõ (SRCH-03) trên chỉ mục {@code search.listing} (ADR-0017).
 *
 * <ol>
 *   <li>{@code prefix}: tách chữ khách gõ thành từ, bỏ dấu, như lúc lập chỉ mục; mỗi từ thành
 *       {@code 'từ':*} (khớp từ bắt đầu bằng nó), nối bằng {@code &}. Khách đang gõ dở nên mọi từ
 *       đều là đầu từ, không chỉ từ cuối. Không có từ nào thì tsquery là NULL, không dòng nào khớp.
 *       {@code quote_literal} đặt từ trong nháy; bộ tách từ không để lại dấu nháy hay gạch chéo.
 *   <li>{@code hit}: mỗi sản phẩm một phối màu khớp, phối màu đứng đầu của sản phẩm trước ({@code
 *       DISTINCT ON}). Gõ "aero trang" thì là phối màu trắng.
 *   <li>{@code top}: bán chạy trước, lấy dư vài dòng. Ba bước trên chỉ đọc chỉ mục: "gi" khớp gần
 *       cả cửa hàng, join từng dòng khớp sang catalog tốn gấp ba (docs/perf/search.md §SRCH-03).
 *   <li>Kiểm lại vài dòng đó trên bảng thật rồi mới cắt còn {@code limit}: chỉ mục trễ tới một
 *       phút, sản phẩm vừa ẩn không được gợi ý.
 * </ol>
 */
@Component
@RequiredArgsConstructor
public class ProductSuggestionJdbcAdapter implements ProductSuggestionReadPort {

    /** Dòng dư để bù cho phối màu vừa ẩn mà chỉ mục chưa biết. */
    private static final int SPARE = 8;

    private static final String SUGGEST =
            """
            WITH prefix AS (
              SELECT to_tsquery('simple', string_agg(quote_literal(t) || ':*', ' & ')) AS query
              FROM unnest(tsvector_to_array(to_tsvector('simple', search.fold(:q)))) AS t),
            hit AS (
              SELECT DISTINCT ON (l.product_id) l.colorway_id, l.sold_count
              FROM search.listing l, prefix
              WHERE l.listed AND l.terms @@ prefix.query
              ORDER BY l.product_id, l.sort_order, l.colorway_id),
            top AS (
              SELECT colorway_id, sold_count FROM hit
              ORDER BY sold_count DESC, colorway_id
              LIMIT :candidates)
            SELECT c.code, p.slug, p.name, c.color_name, c.list_price, c.sale_price, c.currency,
                   (SELECT i.url FROM catalog.colorway_image i
                     WHERE i.colorway_id = c.id AND i.position = 0) AS image_url
            FROM top
            JOIN catalog.colorway c ON c.id = top.colorway_id
            JOIN catalog.product p ON p.id = c.product_id
            WHERE p.status = 'PUBLISHED' AND NOT c.hidden
            ORDER BY top.sold_count DESC, p.name, c.id
            LIMIT :limit
            """;

    private final JdbcClient jdbc;

    @Override
    public List<ProductSuggestionView> suggest(String q, int limit) {
        return jdbc.sql(SUGGEST)
                .param("q", q)
                .param("limit", limit)
                .param("candidates", limit + SPARE)
                .query(ProductSuggestionJdbcAdapter::toView)
                .list();
    }

    private static ProductSuggestionView toView(ResultSet rs, int row) throws SQLException {
        Currency currency = Currency.getInstance(rs.getString("currency").strip());
        Money list = Money.ofMinor(rs.getLong("list_price"), currency);
        long saleAmount = rs.getLong("sale_price");
        Money sale = rs.wasNull() ? null : Money.ofMinor(saleAmount, currency);
        return new ProductSuggestionView(
                rs.getString("code"),
                rs.getString("slug"),
                rs.getString("name"),
                rs.getString("color_name"),
                rs.getString("image_url"),
                new PriceView(
                        MoneyView.from(list),
                        MoneyView.from(sale),
                        sale == null ? null : sale.discountPercentFrom(list)));
    }
}
