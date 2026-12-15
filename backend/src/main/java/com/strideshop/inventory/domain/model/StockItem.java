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
 * <p>Giữ, bán và nhả hàng <b>không</b> nằm ở đây: nhiều khách tranh một SKU cùng lúc nên phải là
 * UPDATE có điều kiện ở {@code StockReservationJdbcAdapter} (ADR-0005). Class này dùng để đọc mức
 * tồn và cho nhân viên nhập, chỉnh kho.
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

    /**
     * Kho có đủ cho {@code quantity} đơn vị không (FR-CART-05). Chỉ là ảnh chụp lúc đọc, không giữ
     * hàng: đủ lúc xem giỏ vẫn có thể thiếu lúc đặt.
     */
    public StockCoverage coverage(int quantity) {
        requirePositive(quantity);
        int a = available();
        if (a == 0) {
            return StockCoverage.OUT;
        }
        return a < quantity ? StockCoverage.SHORT : StockCoverage.IN_STOCK;
    }

    private static void requirePositive(int quantity) {
        if (quantity <= 0) {
            throw new IllegalArgumentException("Quantity must be positive: " + quantity);
        }
    }
}
