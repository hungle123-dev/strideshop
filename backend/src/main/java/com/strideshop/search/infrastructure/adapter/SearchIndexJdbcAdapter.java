package com.strideshop.search.infrastructure.adapter;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

import com.strideshop.search.application.port.driven.SearchIndexWritePort;

import lombok.RequiredArgsConstructor;

/**
 * Dựng lại {@code search.listing} và {@code search.word} từ catalog và tồn kho (V34, ADR-0017). Như
 * ProductListingJdbcAdapter, chỉ đọc bảng của catalog và inventory; ghi bảng của search.
 *
 * <p>Không xóa hết rồi chép lại: chỉ ghi dòng có gì đổi ({@code IS DISTINCT FROM}), nên mỗi phút
 * thường chỉ vài dòng (tồn kho của vài size) thay vì cả bảng, và bảng không phình vì dòng chết.
 */
@Component
@RequiredArgsConstructor
public class SearchIndexJdbcAdapter implements SearchIndexWritePort {

    /**
     * Chữ để tìm của một phối màu: tên sản phẩm, dòng, tên màu, nhãn tiếng Việt của họ màu, tên mọi
     * danh mục trên đường đi ("Nam Giày Giày chạy bộ"), nhãn của môn. Bỏ dấu, chữ thường (D-10).
     */
    private static final String UPSERT =
            """
            INSERT INTO search.listing AS l
              (colorway_id, product_id, category_id, listed, gender, line, sport, colors, sizes,
               price, on_sale, sort_order, sold_count, terms, facet_keys)
            SELECT src.*, array_remove(
                     ARRAY['gender:' || src.gender, 'line:' || src.line, 'sport:' || src.sport]
                     || ARRAY(SELECT 'color:' || f FROM unnest(src.colors) f)
                     || ARRAY(SELECT 'size:' || z FROM unnest(src.sizes) z), NULL)
            FROM (
              SELECT c.id, p.id, p.category_id, p.status = 'PUBLISHED' AND NOT c.hidden,
                     p.gender, p.line, p.attributes ->> 'sport' AS sport,
                     c.color_families AS colors, COALESCE(s.sizes, '{}') AS sizes,
                     COALESCE(c.sale_price, c.list_price), c.sale_price IS NOT NULL,
                     c.sort_order, c.sold_count,
                     to_tsvector('simple', search.fold(concat_ws(' ',
                       p.name, p.line, c.color_name,
                       (SELECT string_agg(x.label, ' ') FROM search.label x
                         WHERE x.kind = 'color' AND x.code = ANY (c.color_families)),
                       (SELECT string_agg(a.name, ' ' ORDER BY a.path)
                          FROM catalog.category leaf
                          JOIN catalog.category a
                            ON leaf.path = a.path OR leaf.path LIKE a.path || '/%'
                         WHERE leaf.id = p.category_id),
                       (SELECT x.label FROM search.label x
                         WHERE x.kind = 'sport' AND x.code = p.attributes ->> 'sport'))))
              FROM catalog.colorway c
              JOIN catalog.product p ON p.id = c.product_id
              LEFT JOIN (
                SELECT k.colorway_id, array_agg(k.size_label ORDER BY k.size_order) AS sizes
                FROM catalog.sku k
                JOIN inventory.stock_item st ON st.sku_id = k.id
                WHERE NOT k.hidden AND st.on_hand - st.reserved > 0
                GROUP BY k.colorway_id) s ON s.colorway_id = c.id
            ) AS src (colorway_id, product_id, category_id, listed, gender, line, sport, colors,
                      sizes, price, on_sale, sort_order, sold_count, terms)
            ON CONFLICT (colorway_id) DO UPDATE SET
              product_id = EXCLUDED.product_id, category_id = EXCLUDED.category_id,
              listed = EXCLUDED.listed, gender = EXCLUDED.gender, line = EXCLUDED.line,
              sport = EXCLUDED.sport, colors = EXCLUDED.colors, sizes = EXCLUDED.sizes,
              price = EXCLUDED.price, on_sale = EXCLUDED.on_sale,
              sort_order = EXCLUDED.sort_order, sold_count = EXCLUDED.sold_count,
              terms = EXCLUDED.terms, facet_keys = EXCLUDED.facet_keys
            WHERE (l.product_id, l.category_id, l.listed, l.gender, l.line, l.sport, l.colors,
                   l.sizes, l.price, l.on_sale, l.sort_order, l.sold_count, l.terms, l.facet_keys)
                  IS DISTINCT FROM
                  (EXCLUDED.product_id, EXCLUDED.category_id, EXCLUDED.listed, EXCLUDED.gender,
                   EXCLUDED.line, EXCLUDED.sport, EXCLUDED.colors, EXCLUDED.sizes, EXCLUDED.price,
                   EXCLUDED.on_sale, EXCLUDED.sort_order, EXCLUDED.sold_count, EXCLUDED.terms,
                   EXCLUDED.facet_keys)
            """;

    private static final String DELETE_GONE =
            """
            DELETE FROM search.listing l
            WHERE NOT EXISTS (SELECT 1 FROM catalog.colorway c WHERE c.id = l.colorway_id)
            """;

    /** Từ của phối màu đang bán: sửa lỗi gõ không dẫn tới sản phẩm đã ẩn. */
    private static final String WORDS =
            """
            WITH now_listed AS (
              SELECT word FROM ts_stat('SELECT terms FROM search.listing WHERE listed')),
            gone AS (
              DELETE FROM search.word w
              WHERE NOT EXISTS (SELECT 1 FROM now_listed n WHERE n.word = w.word))
            INSERT INTO search.word (word) SELECT word FROM now_listed
            ON CONFLICT DO NOTHING
            """;

    private final JdbcClient jdbc;

    @Override
    public int rebuild() {
        int changed = jdbc.sql(UPSERT).update() + jdbc.sql(DELETE_GONE).update();
        jdbc.sql(WORDS).update();
        return changed;
    }
}
