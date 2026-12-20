package com.strideshop.inventory.domain.service;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

import com.strideshop.common.domain.util.Preconditions;
import com.strideshop.inventory.domain.model.StockItem;
import com.strideshop.inventory.domain.model.StockLevel;

/**
 * Mức tồn kho các cỡ của một phối màu (FR-CAT-06, CAT-09). "Sắp hết" là chuyện của cả phối màu,
 * không của từng cỡ: còn dưới {@value #FEW_SIZES} cỡ hoặc dưới {@value #FEW_PAIRS} đôi thì mọi cỡ
 * còn hàng đều là {@link StockLevel#LOW}, để trang sản phẩm báo "Sắp hết hàng".
 */
public final class ColorwayStock {

    public static final int FEW_SIZES = 5;
    public static final int FEW_PAIRS = 10;

    private ColorwayStock() {}

    /**
     * @param skuIds các cỡ khách <b>thấy</b> của phối màu (đã bỏ cỡ ẩn), theo thứ tự hiển thị
     * @param stock dòng tồn kho tìm được; cỡ không có dòng nào là hết hàng
     * @return mỗi cỡ một mức, đúng thứ tự {@code skuIds}
     */
    public static Map<UUID, StockLevel> levels(
            Collection<UUID> skuIds, Collection<StockItem> stock) {
        Preconditions.requireNonNull(skuIds, "skuIds");
        Preconditions.requireNonNull(stock, "stock");
        Map<UUID, StockLevel> levels = new LinkedHashMap<>();
        skuIds.forEach(id -> levels.put(id, StockLevel.OUT));
        int sizes = 0;
        long pairs = 0;
        for (StockItem item : stock) {
            // chỉ tính cỡ được hỏi: dòng tồn kho của cỡ khác không được làm phối màu "còn nhiều"
            if (levels.containsKey(item.getSkuId()) && item.available() > 0) {
                levels.put(item.getSkuId(), StockLevel.IN_STOCK);
                sizes++;
                pairs += item.available();
            }
        }
        if (sizes < FEW_SIZES || pairs < FEW_PAIRS) {
            levels.replaceAll((id, level) -> level == StockLevel.OUT ? level : StockLevel.LOW);
        }
        return levels;
    }
}
