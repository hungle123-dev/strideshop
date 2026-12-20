package com.strideshop.search.application.port.driven;

/** Chỉ mục của search (ADR-0017): bản sao hẹp của catalog + tồn kho, dựng lại từ bảng gốc. */
public interface SearchIndexWritePort {

    /**
     * Đưa chỉ mục về khớp catalog và tồn kho lúc này: ghi dòng đổi, xóa dòng không còn, cập nhật từ
     * điển.
     *
     * @return số dòng chỉ mục đã ghi hoặc xóa
     */
    int rebuild();
}
