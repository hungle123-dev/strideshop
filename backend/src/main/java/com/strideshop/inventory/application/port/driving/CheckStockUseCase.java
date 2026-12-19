package com.strideshop.inventory.application.port.driving;

import java.util.Map;
import java.util.UUID;

import com.strideshop.inventory.application.dto.StockCheckView;

/**
 * Module khác (cart) hỏi kho có đủ cho số lượng khách đang muốn không (FR-CART-05). Trả mức dạng
 * chuỗi ({@code IN_STOCK}, {@code SHORT}, {@code OUT}) như {@link GetAvailabilityUseCase}, không
 * trả con số tồn. Chỉ đọc, không giữ hàng: lúc đặt đơn vẫn có thể thiếu.
 */
public interface CheckStockUseCase {

    /**
     * @param quantities số lượng muốn mua theo SKU, mỗi số lớn hơn 0
     * @return mỗi SKU được hỏi đều có trong kết quả, theo thứ tự của {@code quantities}; SKU chưa
     *     có tồn kho là {@code OUT}
     */
    Map<UUID, StockCheckView> coverageOf(Map<UUID, Integer> quantities);

    /**
     * Đủ hàng cho mọi dòng chưa (REV-08), đọc thôi, không giữ.
     *
     * @throws com.strideshop.inventory.domain.exception.StockShortageException {@code
     *     INSUFFICIENT_STOCK}, kèm từng dòng thiếu như khi đặt đơn
     */
    void requireOrderable(Map<UUID, Integer> quantities);
}
