package com.strideshop.catalog.application.port.driving;

import java.util.Map;
import java.util.UUID;

/** Số đôi đã bán của từng phối màu ({@code sold_count}), cho cách sắp "bán chạy" (FR-SRCH-03). */
public interface RecordSalesUseCase {

    /**
     * @param quantities số lượng vừa bán theo SKU; SKU không còn trong catalog thì bỏ qua
     */
    void sold(Map<UUID, Integer> quantities);

    /** Đơn đã bán bị huỷ: trừ lại đúng số đã cộng, không xuống dưới 0. */
    void unsold(Map<UUID, Integer> quantities);
}
