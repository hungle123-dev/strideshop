package com.strideshop.search.application.dto;

import java.util.List;

/**
 * Chữ khách gõ, đã đối chiếu với từ điển của chỉ mục (SRCH-02, ADR-0017): mỗi phần tử là các từ có
 * thật thay được cho một từ khách gõ. Từ gõ đúng chỉ có chính nó; từ gõ sai có tối đa vài từ gần
 * nhất ("runer" → "runner"). Một phối màu khớp khi chứa ít nhất một lựa chọn của <b>mọi</b> từ.
 *
 * @param words {@code null} khi không tìm theo chữ
 */
public record SearchTerms(List<List<String>> words) {

    /** Không tìm theo chữ: không lọc gì. */
    public static final SearchTerms ANY = new SearchTerms(null);

    public SearchTerms {
        words = words == null ? null : words.stream().map(List::copyOf).toList();
    }

    public boolean isAny() {
        return words == null;
    }

    /**
     * Không phối màu nào khớp được: khách gõ toàn dấu câu, hoặc một từ không giống từ nào trong cửa
     * hàng. Khỏi hỏi DB.
     */
    public boolean matchesNothing() {
        return words != null && (words.isEmpty() || words.stream().anyMatch(List::isEmpty));
    }
}
