package com.strideshop.search.infrastructure.restapi.uidto.response;

import java.util.List;

import com.strideshop.search.application.dto.FacetCountsView;

/** Số đếm của bộ lọc PLP (FR-SRCH-06, D-9). Giá trị viết như tham số lọc nhận. */
public record FacetCountsResponse(
        List<FacetValueResponse> gender,
        List<FacetValueResponse> line,
        List<FacetValueResponse> sport,
        List<FacetValueResponse> color,
        List<FacetValueResponse> size) {

    public record FacetValueResponse(String value, long count) {

        static List<FacetValueResponse> from(List<FacetCountsView.FacetValue> values) {
            return values.stream().map(v -> new FacetValueResponse(v.value(), v.count())).toList();
        }
    }

    public static FacetCountsResponse from(FacetCountsView view) {
        return new FacetCountsResponse(
                FacetValueResponse.from(view.gender()),
                FacetValueResponse.from(view.line()),
                FacetValueResponse.from(view.sport()),
                FacetValueResponse.from(view.color()),
                FacetValueResponse.from(view.size()));
    }
}
