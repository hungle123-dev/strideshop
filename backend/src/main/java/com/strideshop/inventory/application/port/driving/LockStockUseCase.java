package com.strideshop.inventory.application.port.driving;

import java.util.Collection;
import java.util.UUID;

/**
 * Khóa trước dòng tồn kho của nhiều SKU, theo cùng thứ tự SKU mà giữ / nhả / trừ kho dùng
 * (ADR-0005). Cho bên gọi làm <b>nhiều</b> thao tác kho trong một transaction (thay đơn BD-09: nhả
 * hàng đơn cũ rồi giữ hàng đơn mới): mỗi thao tác tự khóa theo thứ tự, nhưng nối hai lượt thì không
 * còn, hai transaction có thể chờ nhau (deadlock).
 */
public interface LockStockUseCase {

    /** Bắt buộc chạy trong transaction của bên gọi; khóa giữ tới khi transaction đó kết thúc. */
    void lock(Collection<UUID> skuIds);
}
