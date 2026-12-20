package com.strideshop.search.application.dto;

import java.util.List;
import java.util.Locale;
import java.util.Set;

import com.strideshop.search.domain.exception.InvalidSearchCriteriaException;

/**
 * Bộ lọc PLP (FR-SRCH-01..03, docs/06 §2). Giá trị trong cùng một bộ lọc là OR, giữa các bộ lọc là
 * AND; danh sách rỗng nghĩa là không lọc. Kiểm tra ngay khi tạo, sai thì 400 {@code
 * VALIDATION_FAILED}.
 *
 * @param category slug danh mục, lấy cả cây con; {@code null} = mọi danh mục
 * @param q chữ khách gõ để tìm (FR-SRCH-05, SRCH-02); {@code null} = không tìm theo chữ
 * @param sizes nhãn size, chỉ giữ colorway còn hàng ở ít nhất một size (FR-SRCH-02, CAT-06)
 * @param priceMin giá hiệu lực tối thiểu (giá sale nếu có), đơn vị nhỏ nhất
 * @param page số trang đếm từ 0 (API đếm từ 1, {@code UIPageRequestInput} đổi trước khi vào đây)
 */
public record ProductSearchCriteria(
        String category,
        String q,
        List<String> genders,
        List<String> lines,
        List<String> colors,
        List<String> sports,
        List<String> sizes,
        Long priceMin,
        Long priceMax,
        boolean onSale,
        ProductSort sort,
        int page,
        int pageSize) {

    public static final int DEFAULT_PAGE_SIZE = 48;
    public static final int MAX_PAGE_SIZE = 96;
    public static final int MAX_QUERY_LENGTH = 100;

    // Khớp CHECK của catalog.product (V1). Module search không import enum của catalog.domain.
    private static final Set<String> GENDERS = Set.of("MEN", "WOMEN", "KIDS", "UNISEX");
    private static final Set<String> LINES =
            Set.of("HERITAGE", "PERFORMANCE", "SPORTSWEAR", "OTHER");

    public ProductSearchCriteria {
        genders = upper(genders);
        lines = upper(lines);
        colors = lower(colors);
        sports = lower(sports);
        sizes = sizes == null ? List.of() : sizes.stream().map(String::strip).toList();
        requireAllIn(genders, GENDERS, "gender");
        requireAllIn(lines, LINES, "line");
        if (sort == null) {
            sort = ProductSort.NEWEST;
        }
        if (page < 0) {
            throw new InvalidSearchCriteriaException("page must be >= 0, got " + page);
        }
        if (pageSize < 1 || pageSize > MAX_PAGE_SIZE) {
            throw new InvalidSearchCriteriaException(
                    "pageSize must be 1.." + MAX_PAGE_SIZE + ", got " + pageSize);
        }
        if ((priceMin != null && priceMin < 0) || (priceMax != null && priceMax < 0)) {
            throw new InvalidSearchCriteriaException("Prices must not be negative");
        }
        if (priceMin != null && priceMax != null && priceMin > priceMax) {
            throw new InvalidSearchCriteriaException("priceMin must not exceed priceMax");
        }
        category = category == null || category.isBlank() ? null : category.strip();
        q = q == null || q.isBlank() ? null : q.strip();
        if (q != null && q.length() > MAX_QUERY_LENGTH) {
            throw new InvalidSearchCriteriaException(
                    "q must be at most " + MAX_QUERY_LENGTH + " characters");
        }
    }

    /** Cùng bộ lọc, bỏ trang và cách sắp: số đếm facet không phụ thuộc hai thứ đó. */
    public ProductSearchCriteria filtersOnly() {
        return new ProductSearchCriteria(
                category,
                q,
                genders,
                lines,
                colors,
                sports,
                sizes,
                priceMin,
                priceMax,
                onSale,
                ProductSort.NEWEST,
                0,
                DEFAULT_PAGE_SIZE);
    }

    public long offset() {
        return (long) page * pageSize;
    }

    private static List<String> upper(List<String> values) {
        return values == null
                ? List.of()
                : values.stream().map(v -> v.strip().toUpperCase(Locale.ROOT)).distinct().toList();
    }

    private static List<String> lower(List<String> values) {
        return values == null
                ? List.of()
                : values.stream().map(v -> v.strip().toLowerCase(Locale.ROOT)).distinct().toList();
    }

    private static void requireAllIn(List<String> values, Set<String> allowed, String name) {
        for (String value : values) {
            if (!allowed.contains(value)) {
                throw new InvalidSearchCriteriaException(
                        name + " must be one of " + allowed + ", got " + value);
            }
        }
    }
}
