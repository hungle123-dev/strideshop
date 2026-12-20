package com.strideshop.search.application.dto;

import java.util.List;

/**
 * Số phối màu cho từng giá trị bộ lọc (FR-SRCH-06). Mỗi bộ lọc đếm theo mọi bộ lọc khác đang chọn,
 * <b>bỏ qua chính nó</b> (M6 D-9): đã chọn "Đen" vẫn thấy "Trắng (12)". Giá trị không có phối màu
 * nào thì không có mặt. Đếm trên chỉ mục của search, nên có thể trễ tới một lần làm mới (ADR-0017).
 */
public record FacetCountsView(
        List<FacetValue> gender,
        List<FacetValue> line,
        List<FacetValue> sport,
        List<FacetValue> color,
        List<FacetValue> size) {

    public static final FacetCountsView EMPTY =
            new FacetCountsView(List.of(), List.of(), List.of(), List.of(), List.of());

    /** Giá trị như tham số lọc nhận: {@code MEN}, {@code HERITAGE}, {@code running}, … */
    public record FacetValue(String value, long count) {}
}
