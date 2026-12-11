package com.strideshop.search.application.dto;

import java.util.Arrays;
import java.util.Locale;

import com.strideshop.search.domain.exception.InvalidSearchCriteriaException;

/** Kiểu sắp xếp PLP (FR-SRCH-03); giá trị tham số URL viết thường, ví dụ {@code price_asc}. */
public enum ProductSort {
    PRICE_ASC,
    PRICE_DESC,
    NEWEST,
    TOP_SELLERS;

    public static ProductSort fromParam(String value) {
        return Arrays.stream(values())
                .filter(sort -> sort.param().equals(value))
                .findFirst()
                .orElseThrow(
                        () ->
                                new InvalidSearchCriteriaException(
                                        "sort must be one of price_asc, price_desc, newest,"
                                                + " top_sellers; got "
                                                + value));
    }

    public String param() {
        return name().toLowerCase(Locale.ROOT);
    }
}
