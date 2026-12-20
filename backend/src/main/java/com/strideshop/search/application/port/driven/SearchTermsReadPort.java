package com.strideshop.search.application.port.driven;

import java.util.List;

/** Từ điển của chỉ mục tìm kiếm (ADR-0017). */
public interface SearchTermsReadPort {

    /**
     * Tách chữ khách gõ thành từ (bỏ dấu, chữ thường, như lúc lập chỉ mục), rồi với mỗi từ trả các
     * từ có thật thay được nó: chính nó nếu có, không thì vài từ gần nhất. Danh sách rỗng ở một từ
     * nghĩa là không có gì gần.
     */
    List<List<String>> resolve(String q);
}
