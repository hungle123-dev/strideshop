package com.strideshop.ordering.application.dto;

import java.time.Instant;

import com.strideshop.common.application.dto.MoneyView;
import com.strideshop.ordering.domain.model.OrderStatus;

/**
 * Đơn vừa đặt.
 *
 * @param status {@code CONFIRMED_COD} với COD, {@code PENDING_PAYMENT} với thẻ
 * @param reservationExpiresAt hạn trả tiền của đơn thẻ (FR-CHK-02); {@code null} với COD vì hàng đã
 *     trừ ngay (M3 plan D-12)
 * @param payment PaymentIntent của đơn thẻ; {@code null} với COD
 * @param accessToken token gốc cho cookie {@code order_access} (M3 plan D-10); DB chỉ giữ băm
 */
public record PlacedOrderView(
        String orderNumber,
        OrderStatus status,
        MoneyView total,
        Instant reservationExpiresAt,
        PaymentIntentView payment,
        String accessToken) {

    /** Che {@code accessToken} khi ghi log. */
    @Override
    public String toString() {
        return "PlacedOrderView[orderNumber=" + orderNumber + ", status=" + status + "]";
    }
}
