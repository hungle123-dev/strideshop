package com.strideshop.ordering.application.port.driving;

import java.util.Optional;
import java.util.UUID;

import com.strideshop.ordering.application.dto.OrderEmailView;

/**
 * Đọc phần không đổi của đơn cho email đơn hàng (NOTI-01). Chỉ module {@code notification} gọi, từ
 * sự kiện của chính đơn đó, nên không kiểm quyền xem như {@link GetOrderUseCase}.
 */
public interface GetOrderForEmailUseCase {

    /** Rỗng khi không có đơn: sự kiện của đơn không còn, không có gì để gửi. */
    Optional<OrderEmailView> get(UUID orderId);
}
