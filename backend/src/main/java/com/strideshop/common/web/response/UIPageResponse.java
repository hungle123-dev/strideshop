package com.strideshop.common.web.response;

import java.util.List;

import org.springframework.data.domain.Page;

/**
 * Vỏ chung cho response phân trang (theo A1A). {@code number} đếm từ 1 cho khớp tham số {@code
 * page} client gửi lên; {@code Page} của Spring Data đếm từ 0.
 */
public record UIPageResponse<T>(
        int number,
        int size,
        long totalElements,
        int totalPages,
        int numberOfElements,
        List<T> content) {

    public static <T> UIPageResponse<T> from(Page<T> page) {
        return from(page.getContent(), page);
    }

    /** {@code content} đã đổi sang kiểu response, {@code page} chỉ lấy số liệu trang. */
    public static <T> UIPageResponse<T> from(List<T> content, Page<?> page) {
        return new UIPageResponse<>(
                page.getNumber() + 1,
                page.getSize(),
                page.getTotalElements(),
                page.getTotalPages(),
                page.getNumberOfElements(),
                content);
    }
}
