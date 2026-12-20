package com.strideshop.search.application.port.driving;

public interface RefreshSearchIndexUseCase {

    /**
     * Dựng lại chỉ mục tìm kiếm từ catalog và tồn kho (job mỗi phút, ADR-0017).
     *
     * @return số dòng đã ghi hoặc xóa
     */
    int refresh();
}
