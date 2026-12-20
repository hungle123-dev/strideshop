package com.strideshop.search.infrastructure.adapter;

import java.util.List;
import java.util.stream.Collectors;

import com.strideshop.search.application.dto.SearchTerms;

/**
 * Chữ đã đối chiếu → chuỗi cho {@code to_tsquery('simple', …)}: các lựa chọn của một từ nối bằng
 * {@code |}, các từ nối bằng {@code &}. {@code [[aero], [runner, runners]]} → {@code ('aero') &
 * ('runner' | 'runners')}. Mỗi từ nằm trong nháy đơn, nháy và gạch chéo bên trong được thoát, nên
 * chữ khách gõ không thành cú pháp của tsquery.
 */
final class TsQuery {

    private TsQuery() {}

    static String of(SearchTerms terms) {
        return terms.words().stream().map(TsQuery::anyOf).collect(Collectors.joining(" & "));
    }

    private static String anyOf(List<String> choices) {
        return choices.stream().map(TsQuery::quoted).collect(Collectors.joining(" | ", "(", ")"));
    }

    private static String quoted(String word) {
        return "'" + word.replace("\\", "\\\\").replace("'", "''") + "'";
    }
}
