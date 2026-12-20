package com.strideshop.search.infrastructure.adapter;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import com.strideshop.search.application.dto.FacetCountsView;
import com.strideshop.search.application.dto.FacetCountsView.FacetValue;
import com.strideshop.search.application.dto.ProductSearchCriteria;
import com.strideshop.search.application.dto.SearchTerms;
import com.strideshop.search.application.port.driven.FacetCountsReadPort;

/**
 * Đếm facet trên chỉ mục của search (ADR-0017), một câu SQL, một lượt qua các dòng khớp.
 *
 * <p>Mỗi dòng chỉ mục có sẵn mảng {@code facet_keys} ({@code gender:MEN}, {@code color:black},
 * {@code size:42}…). Câu SQL:
 *
 * <ol>
 *   <li>{@code m}: các phối màu qua mọi bộ lọc <b>không phải facet</b> (danh mục, giá, đang sale,
 *       chữ), kèm một cờ cho mỗi bộ lọc facet: dòng này có qua bộ lọc giới tính không, qua màu
 *       không…; bộ lọc chưa chọn thì cờ luôn đúng.
 *   <li>Trải mảng khóa ra, mỗi khóa một dòng, và chỉ đếm khóa khi dòng qua mọi bộ lọc facet
 *       <b>trừ</b> bộ lọc của chính khóa đó (D-9): đã chọn đen thì khóa {@code color:white} vẫn
 *       được đếm theo các bộ lọc còn lại, nên khách thấy "Trắng (12)" để đổi ý.
 * </ol>
 *
 * Trang không tìm theo chữ (danh mục) giống nhau với mọi khách nên được nhớ {@code
 * strideshop.search.facet-cache-ttl} (60 giây): danh mục gốc là trường hợp đếm nhiều dòng nhất
 * (docs/perf/search.md).
 */
@Component
public class FacetCountsJdbcAdapter implements FacetCountsReadPort {

    private static final List<String> FACETS = List.of("gender", "line", "sport", "color", "size");

    private final JdbcClient jdbc;
    private final Cache<ProductSearchCriteria, FacetCountsView> categoryPages;

    public FacetCountsJdbcAdapter(
            JdbcClient jdbc,
            @Value("${strideshop.search.facet-cache-ttl:PT60S}") Duration cacheTtl) {
        this.jdbc = jdbc;
        this.categoryPages =
                Caffeine.newBuilder().maximumSize(1_000).expireAfterWrite(cacheTtl).build();
    }

    @Override
    public FacetCountsView count(ProductSearchCriteria criteria, SearchTerms terms) {
        if (terms.isAny()) {
            return categoryPages.get(criteria, c -> query(c, terms));
        }
        return query(criteria, terms);
    }

    private FacetCountsView query(ProductSearchCriteria criteria, SearchTerms terms) {
        Map<String, Object> params = new HashMap<>();
        String sql =
                """
                WITH m AS MATERIALIZED (
                  SELECT l.facet_keys,
                         %s AS by_gender, %s AS by_line, %s AS by_sport,
                         %s AS by_color, %s AS by_size
                  FROM search.listing l
                  WHERE %s)
                SELECT k AS facet_key, count(*) AS n
                FROM m, unnest(m.facet_keys) AS k
                WHERE CASE split_part(k, ':', 1)
                        WHEN 'gender' THEN by_line AND by_sport AND by_color AND by_size
                        WHEN 'line' THEN by_gender AND by_sport AND by_color AND by_size
                        WHEN 'sport' THEN by_gender AND by_line AND by_color AND by_size
                        WHEN 'color' THEN by_gender AND by_line AND by_sport AND by_size
                        WHEN 'size' THEN by_gender AND by_line AND by_sport AND by_color
                      END
                GROUP BY k
                """
                        .formatted(
                                passes(
                                        "l.gender IN (:genders)",
                                        "genders",
                                        criteria.genders(),
                                        params),
                                passes("l.line IN (:lines)", "lines", criteria.lines(), params),
                                passes("l.sport IN (:sports)", "sports", criteria.sports(), params),
                                passesArray("l.colors", "colors", criteria.colors(), params),
                                passesArray("l.sizes", "sizes", criteria.sizes(), params),
                                where(criteria, terms, params));
        Map<String, List<FacetValue>> byFacet = new HashMap<>();
        FACETS.forEach(f -> byFacet.put(f, new ArrayList<>()));
        jdbc.sql(sql)
                .params(params)
                .query(
                        (rs, n) -> {
                            String key = rs.getString("facet_key");
                            int colon = key.indexOf(':');
                            byFacet.get(key.substring(0, colon))
                                    .add(new FacetValue(key.substring(colon + 1), rs.getLong("n")));
                            return null;
                        })
                .list();
        Comparator<FacetValue> mostFirst =
                Comparator.comparingLong(FacetValue::count)
                        .reversed()
                        .thenComparing(FacetValue::value);
        byFacet.values().forEach(values -> values.sort(mostFirst));
        return new FacetCountsView(
                List.copyOf(byFacet.get("gender")),
                List.copyOf(byFacet.get("line")),
                List.copyOf(byFacet.get("sport")),
                List.copyOf(byFacet.get("color")),
                List.copyOf(byFacet.get("size")));
    }

    /** Cờ "dòng qua bộ lọc này": bộ lọc chưa chọn thì luôn đúng. */
    private static String passes(
            String condition, String name, List<String> values, Map<String, Object> params) {
        if (values.isEmpty()) {
            return "true";
        }
        params.put(name, values);
        return "(" + condition + ")";
    }

    /** {@code &&}: hai mảng có phần tử chung, tức OR giữa các giá trị được chọn. */
    private static String passesArray(
            String column, String name, List<String> values, Map<String, Object> params) {
        if (values.isEmpty()) {
            return "true";
        }
        params.put(name, values.toArray(String[]::new));
        return "(" + column + " && CAST(:" + name + " AS text[]))";
    }

    /** Bộ lọc không phải facet: lọc thẳng, như ProductListingJdbcAdapter. */
    private static String where(
            ProductSearchCriteria criteria, SearchTerms terms, Map<String, Object> params) {
        List<String> conditions = new ArrayList<>();
        conditions.add("l.listed");
        if (criteria.category() != null) {
            conditions.add(
                    """
                    l.category_id IN (
                      SELECT d.id FROM catalog.category d
                      JOIN catalog.category r ON r.slug = :category
                      WHERE d.path = r.path OR d.path LIKE r.path || '/%')\
                    """);
            params.put("category", criteria.category());
        }
        if (criteria.priceMin() != null) {
            conditions.add("l.price >= :priceMin");
            params.put("priceMin", criteria.priceMin());
        }
        if (criteria.priceMax() != null) {
            conditions.add("l.price <= :priceMax");
            params.put("priceMax", criteria.priceMax());
        }
        if (criteria.onSale()) {
            conditions.add("l.on_sale");
        }
        if (!terms.isAny()) {
            conditions.add("l.terms @@ to_tsquery('simple', :terms)");
            params.put("terms", TsQuery.of(terms));
        }
        return String.join("\n    AND ", conditions);
    }
}
