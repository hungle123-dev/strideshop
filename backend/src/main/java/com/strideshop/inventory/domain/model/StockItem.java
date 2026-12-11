package com.strideshop.inventory.domain.model;

import java.util.UUID;

import com.strideshop.common.domain.model.AggregateRoot;
import com.strideshop.common.domain.util.Preconditions;
import com.strideshop.inventory.domain.exception.InsufficientStockException;

import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * Tồn kho của một SKU.
 *
 * <p>Bất biến (NFR-CONS-01): {@code 0 <= reserved <= onHand}, nên {@code available() >= 0}. Thao
 * tác nào cũng giữ bất biến hoặc ném lỗi mà không đổi trạng thái.
 *
 * <table>
 *   <caption>Các thao tác</caption>
 *   <tr><th>Thao tác</th><th>onHand</th><th>reserved</th><th>Khi nào</th></tr>
 *   <tr><td>reserve</td><td></td><td>+q</td><td>bắt đầu checkout</td></tr>
 *   <tr><td>release</td><td></td><td>-q</td><td>giữ hàng hết hạn / huỷ trước khi trả tiền</td></tr>
 *   <tr><td>commit</td><td>-q</td><td>-q</td><td>thanh toán thành công</td></tr>
 *   <tr><td>restock</td><td>+q</td><td></td><td>huỷ đơn đã trả tiền / nhập hàng</td></tr>
 * </table>
 *
 * <p>Class này giữ quy tắc trong bộ nhớ. Khi nhiều request đồng thời, DB giữ cùng quy tắc bằng
 * UPDATE có điều kiện và CHECK constraint (ADR-0005).
 */
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class StockItem extends AggregateRoot<UUID> {

    private UUID skuId;
    private int onHand;
    private int reserved;

    @Builder
    private static StockItem rehydrate(UUID skuId, int onHand, int reserved) {
        StockItem item = new StockItem();
        item.skuId = skuId;
        item.onHand = onHand;
        item.reserved = reserved;
        return item;
    }

    public static StockItem of(UUID skuId, int onHand) {
        Preconditions.requireNonNull(skuId, "skuId");
        if (onHand < 0) {
            throw new IllegalArgumentException("onHand must not be negative: " + onHand);
        }
        return StockItem.builder().skuId(skuId).onHand(onHand).build();
    }

    @Override
    public UUID getId() {
        return skuId;
    }

    public void reserve(int quantity) {
        requirePositive(quantity);
        if (quantity > available()) {
            throw new InsufficientStockException(skuId, quantity, available());
        }
        reserved += quantity;
    }

    public void release(int quantity) {
        requirePositive(quantity);
        requireReserved(quantity);
        reserved -= quantity;
    }

    public void commit(int quantity) {
        requirePositive(quantity);
        requireReserved(quantity);
        reserved -= quantity;
        onHand -= quantity;
    }

    public void restock(int quantity) {
        requirePositive(quantity);
        onHand = Math.addExact(onHand, quantity);
    }

    /** Admin chỉnh tay (kiểm kê, hàng hỏng...). Không được giảm xuống dưới số đang giữ. */
    public void adjust(int delta) {
        if (delta == 0) {
            throw new IllegalArgumentException("Adjustment must not be zero");
        }
        if (delta < 0 && -delta > available()) {
            throw new InsufficientStockException(skuId, -delta, available());
        }
        onHand = Math.addExact(onHand, delta);
    }

    public int available() {
        return onHand - reserved;
    }

    /** Mức tồn kho để hiển thị; {@code lowThreshold} tính cả bằng (FR-CAT-06). */
    public StockLevel level(int lowThreshold) {
        int a = available();
        if (a == 0) {
            return StockLevel.OUT;
        }
        return a <= lowThreshold ? StockLevel.LOW : StockLevel.IN_STOCK;
    }

    private static void requirePositive(int quantity) {
        if (quantity <= 0) {
            throw new IllegalArgumentException("Quantity must be positive: " + quantity);
        }
    }

    private void requireReserved(int quantity) {
        if (quantity > reserved) {
            throw new IllegalStateException(
                    "Cannot release/commit %d of %s: only %d reserved"
                            .formatted(quantity, skuId, reserved));
        }
    }
}
