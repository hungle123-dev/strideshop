package com.strideshop.cart.domain.model;

import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import com.strideshop.cart.domain.exception.CartItemNotFoundException;
import com.strideshop.common.domain.model.AggregateRoot;
import com.strideshop.common.domain.util.Preconditions;

import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * Giỏ hàng của khách vãng lai hoặc khách đã đăng nhập (FR-CART-01..04).
 *
 * <p>Bất biến: mỗi SKU một dòng, số lượng 1..{@link CartLine#MAX_QUANTITY}; các dòng giữ thứ tự
 * thêm vào. Thao tác lỗi không làm đổi giỏ.
 */
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Cart extends AggregateRoot<UUID> {

    private UUID id;

    /** {@code null} với khách vãng lai. */
    private UUID customerId;

    private Map<UUID, CartLine> lines = new LinkedHashMap<>();
    private Instant updatedAt;

    /**
     * Mã đơn chưa trả gần nhất vừa đưa hàng về giỏ (REV-08), để trang giỏ báo khách vì sao giỏ đổi;
     * {@code null} khi không có gì để báo. Mất đi khi khách tự sửa giỏ hoặc đặt đơn.
     */
    private String restoredFrom;

    /** Lần đưa về đó có dòng bị cắt ở {@link CartLine#MAX_QUANTITY}. */
    private boolean restoredCapped;

    @Builder
    private static Cart rehydrate(
            UUID id,
            UUID customerId,
            List<CartLine> lines,
            Instant updatedAt,
            String restoredFrom,
            boolean restoredCapped) {
        Cart cart = new Cart();
        cart.id = id;
        cart.customerId = customerId;
        cart.updatedAt = updatedAt;
        cart.restoredFrom = restoredFrom;
        cart.restoredCapped = restoredFrom != null && restoredCapped;
        if (lines != null) {
            lines.forEach(line -> cart.lines.put(line.skuId(), line));
        }
        return cart;
    }

    public static Cart forGuest(Instant now) {
        Preconditions.requireNonNull(now, "now");
        return Cart.builder().id(UUID.randomUUID()).updatedAt(now).build();
    }

    public static Cart forCustomer(UUID customerId, Instant now) {
        Preconditions.requireNonNull(customerId, "customerId");
        Preconditions.requireNonNull(now, "now");
        return Cart.builder().id(UUID.randomUUID()).customerId(customerId).updatedAt(now).build();
    }

    /** Cộng thêm vào số lượng hiện có của SKU (nếu đã có). */
    public void addItem(UUID skuId, int quantity, Instant now) {
        if (quantity < 1) {
            throw new IllegalArgumentException("Quantity must be positive: " + quantity);
        }
        put(new CartLine(skuId, Math.addExact(quantityOf(skuId), quantity)), now);
        forgetRestore();
    }

    public void changeQuantity(UUID skuId, int quantity, Instant now) {
        if (!lines.containsKey(skuId)) {
            throw new CartItemNotFoundException(skuId);
        }
        put(new CartLine(skuId, quantity), now);
        forgetRestore();
    }

    /** Trả về có xoá được dòng nào không; xoá SKU không có trong giỏ thì bỏ qua. */
    public boolean removeItem(UUID skuId, Instant now) {
        boolean removed = lines.remove(skuId) != null;
        if (removed) {
            touch(now);
            forgetRestore();
        }
        return removed;
    }

    /**
     * Lấy hàng đã mua ra khỏi giỏ: trừ đúng {@code quantity}, hết thì bỏ dòng. Món hoặc số lượng
     * khách thêm sau lúc đặt đơn vẫn còn (TD-17); SKU khách đã tự xóa thì bỏ qua.
     */
    public void takeOut(UUID skuId, int quantity, Instant now) {
        int left = quantityOf(skuId) - quantity;
        if (left > 0) {
            put(new CartLine(skuId, left), now);
        } else {
            removeItem(skuId, now);
        }
        forgetRestore();
    }

    /**
     * Hàng của đơn {@code orderNumber} kết thúc mà chưa trả tiền về lại giỏ (REV-07), và giỏ ghi
     * lại để báo khách (REV-08): hết hạn xảy ra lúc khách không xem, cắt ở {@link
     * CartLine#MAX_QUANTITY} thì khách không tự đoán ra được.
     */
    public void restore(String orderNumber, Map<UUID, Integer> items, Instant now) {
        Preconditions.requireNotBlank(orderNumber, "orderNumber");
        boolean capped = false;
        for (Map.Entry<UUID, Integer> item : items.entrySet()) {
            capped |= putBack(item.getKey(), item.getValue(), now);
        }
        restoredCapped = capped || (orderNumber.equals(restoredFrom) && restoredCapped);
        restoredFrom = orderNumber;
    }

    /**
     * Đưa lại một dòng của đơn kết thúc mà chưa trả tiền (REV-07): cộng vào số đang có, tối đa
     * {@link CartLine#MAX_QUANTITY} mỗi SKU như khi gộp giỏ. Trả về {@code true} nếu bị cắt bớt.
     */
    public boolean putBack(UUID skuId, int quantity, Instant now) {
        if (quantity < 1) {
            throw new IllegalArgumentException("Quantity must be positive: " + quantity);
        }
        int wanted = quantityOf(skuId) + quantity;
        put(new CartLine(skuId, Math.min(wanted, CartLine.MAX_QUANTITY)), now);
        return wanted > CartLine.MAX_QUANTITY;
    }

    /**
     * Giỏ khách vãng lai thành giỏ của tài khoản. Giữ nguyên id: đơn thẻ đang chờ trả tiền của giỏ
     * vẫn nhận ra giỏ này (BD-09).
     */
    public void claimBy(UUID customerId, Instant now) {
        if (!isGuest()) {
            throw new IllegalStateException("Cart " + id + " already belongs to a customer");
        }
        this.customerId = Preconditions.requireNonNull(customerId, "customerId");
        touch(now);
    }

    /**
     * Gộp giỏ khách vãng lai vào giỏ này khi khách đăng nhập (FR-CART-04), mỗi SKU tối đa {@link
     * CartLine#MAX_QUANTITY}. Giỏ kia không đổi. Trả về các SKU bị cắt bớt số lượng.
     */
    public List<UUID> mergeFrom(Cart other, Instant now) {
        if (other.id.equals(id)) {
            throw new IllegalArgumentException("Cannot merge a cart into itself");
        }
        List<UUID> capped = new ArrayList<>();
        for (CartLine line : other.lines.values()) {
            int wanted = quantityOf(line.skuId()) + line.quantity();
            if (wanted > CartLine.MAX_QUANTITY) {
                capped.add(line.skuId());
            }
            lines.put(
                    line.skuId(),
                    new CartLine(line.skuId(), Math.min(wanted, CartLine.MAX_QUANTITY)));
        }
        touch(now);
        return List.copyOf(capped);
    }

    public int quantityOf(UUID skuId) {
        CartLine line = lines.get(skuId);
        return line == null ? 0 : line.quantity();
    }

    public int totalQuantity() {
        return lines.values().stream().mapToInt(CartLine::quantity).sum();
    }

    public boolean isGuest() {
        return customerId == null;
    }

    public List<CartLine> getLines() {
        return List.copyOf(lines.values());
    }

    private void put(CartLine line, Instant now) {
        Preconditions.requireNonNull(now, "now");
        lines.put(line.skuId(), line);
        updatedAt = now;
    }

    private void forgetRestore() {
        restoredFrom = null;
        restoredCapped = false;
    }

    private void touch(Instant now) {
        updatedAt = Preconditions.requireNonNull(now, "now");
    }
}
