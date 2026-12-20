package com.strideshop.inventory.application.port.driving;

import java.util.Collection;
import java.util.Map;
import java.util.UUID;

import com.strideshop.inventory.application.dto.Availability;

/**
 * Module khác (catalog) hỏi SKU nào còn hàng. Trả mức dạng chuỗi ({@code IN_STOCK}, {@code LOW},
 * {@code OUT}) thay vì enum của domain để module gọi không phụ thuộc {@code inventory.domain}; con
 * số chính xác không lộ ra ngoài (docs/06 §4.1).
 */
public interface GetAvailabilityUseCase {

    /** Mỗi SKU được hỏi đều có trong kết quả; SKU chưa có tồn kho là {@code OUT}. */
    Map<UUID, Availability> levelsOf(Collection<UUID> skuIds);

    /** Chỉ dùng với toàn bộ SKU của một phối màu. LOW báo phối màu còn ít lựa chọn hoặc ít đôi. */
    Map<UUID, Availability> forColorway(Collection<UUID> skuIds);
}
