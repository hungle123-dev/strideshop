package com.strideshop.cart.application.port.driven;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.UUID;

/** Giỏ vãng lai bị bỏ quên (CART-06, DISC-01): tìm theo lô và xóa. */
public interface AbandonedCartPort {

    /**
     * Giỏ không có chủ, không đổi gì từ trước {@code before}, xếp theo {@code (updatedAt, id)} và
     * đứng sau {@code after} (null: từ đầu). Đọc theo con trỏ chứ không phải "lô đầu tiên còn lại":
     * giỏ được giữ lại (đang có đơn chờ trả) hay xóa lỗi không làm lô sau gặp lại nó mãi.
     */
    List<Candidate> findGuestCartsNotChangedSince(Instant before, Candidate after, int limit);

    /**
     * Xóa các giỏ trong {@code cartIds} <b>nếu</b> vẫn là giỏ vãng lai và vẫn không đổi từ trước
     * {@code before}: giỏ vừa được thêm món hay vừa gộp vào tài khoản sau lúc đọc lô thì giữ
     * nguyên. Dòng hàng xóa theo (FK {@code ON DELETE CASCADE}).
     *
     * @return số giỏ đã xóa
     */
    int deleteGuestCartsNotChangedSince(Collection<UUID> cartIds, Instant before);

    record Candidate(UUID id, Instant updatedAt) {}
}
