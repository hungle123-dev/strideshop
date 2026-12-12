package com.strideshop.ordering.application.dto;

import com.strideshop.common.domain.util.Preconditions;

/**
 * Một sự kiện cổng thanh toán đã xác thực chữ ký, đổi sang dạng của ordering (ORD-06). Sự kiện
 * ordering không quan tâm thì không thành command.
 *
 * @param eventId id sự kiện ở cổng ({@code evt_...}), khóa dedupe (FR-CHK-08)
 * @param eventType tên gốc ở cổng, chỉ để ghi sổ và log
 * @param providerRef id PaymentIntent ({@code pi_...})
 * @param failureCode mã lỗi của cổng khi {@link Kind#FAILED} (ví dụ {@code card_declined}); {@code
 *     null} nếu không có
 */
public record PaymentEventCommand(
        String eventId, String eventType, Kind kind, String providerRef, String failureCode) {

    public enum Kind {
        /** Đã thu tiền: {@code payment_intent.succeeded}. */
        SUCCEEDED,
        /**
         * Thẻ bị từ chối, khách còn thử lại được (BD-14): {@code payment_intent.payment_failed}.
         */
        FAILED
    }

    public PaymentEventCommand {
        Preconditions.requireNotBlank(eventId, "eventId");
        Preconditions.requireNotBlank(eventType, "eventType");
        Preconditions.requireNonNull(kind, "kind");
        Preconditions.requireNotBlank(providerRef, "providerRef");
    }
}
