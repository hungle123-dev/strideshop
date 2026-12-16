package com.strideshop.inventory.application.port.driving;

import java.util.UUID;

/**
 * Mở dòng tồn kho cho một SKU vừa tạo, số lượng 0 (ADM-01). Có dòng sẵn thì nhập hàng sau này chỉ
 * là câu {@code UPDATE} cộng thêm, không phải lo hai người cùng tạo dòng.
 */
public interface OpenStockUseCase {

    /** Bắt buộc chạy trong transaction tạo SKU: có SKU thì có dòng kho, hoặc không có cả hai. */
    void open(UUID skuId);
}
