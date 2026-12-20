package com.strideshop.search.infrastructure.adapter;

import java.sql.Array;
import java.sql.SQLException;
import java.util.Arrays;
import java.util.List;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

import com.strideshop.search.application.port.driven.SearchTermsReadPort;

import lombok.RequiredArgsConstructor;

/**
 * Tách chữ bằng đúng bộ tách của lúc lập chỉ mục ({@code to_tsvector('simple', search.fold(…))}),
 * nên "Giày", "giay", "GIÀY" ra cùng một từ. Từ có trong từ điển thì giữ nguyên; không có thì lấy 3
 * từ giống nhất theo trigram ({@code %}: độ giống ≥ 0,3), giống hơn trước. Đo ở
 * docs/perf/search.md: 0,4 ms.
 */
@Component
@RequiredArgsConstructor
public class SearchTermsJdbcAdapter implements SearchTermsReadPort {

    private static final int CHOICES = 3;

    private static final String RESOLVE =
            """
            SELECT ARRAY(
                     SELECT w.word FROM search.word w WHERE w.word = t.token
                     UNION ALL
                     SELECT near.word FROM (
                       SELECT w.word FROM search.word w
                       WHERE w.word % t.token
                         AND NOT EXISTS (SELECT 1 FROM search.word e WHERE e.word = t.token)
                       ORDER BY similarity(w.word, t.token) DESC, w.word
                       LIMIT :choices) near
                   ) AS words
            FROM unnest(tsvector_to_array(to_tsvector('simple', search.fold(:q)))) AS t(token)
            """;

    private final JdbcClient jdbc;

    @Override
    public List<List<String>> resolve(String q) {
        return jdbc.sql(RESOLVE)
                .param("q", q)
                .param("choices", CHOICES)
                .query((rs, n) -> words(rs.getArray("words")))
                .list();
    }

    private static List<String> words(Array array) throws SQLException {
        return Arrays.asList((String[]) array.getArray());
    }
}
