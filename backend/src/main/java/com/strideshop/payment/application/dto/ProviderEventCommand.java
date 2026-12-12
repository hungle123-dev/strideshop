package com.strideshop.payment.application.dto;

import com.strideshop.common.domain.util.Preconditions;

/**
 * Một sự kiện của cổng thanh toán đã xác thực chữ ký, đổi sang ngôn ngữ của payment (ORD-06). Sự
 * kiện không cần xử lý thì không thành command.
 *
 * @param eventId id sự kiện ở cổng ({@code evt_...}), khóa dedupe (FR-CHK-08)
 * @param eventType tên gốc ở cổng, chỉ để ghi sổ và log
 * @param providerRef id lần thử ở cổng ({@code pi_...})
 * @param failureCode mã lỗi của cổng khi {@link Kind#FAILED} (ví dụ {@code card_declined}); {@code
 *     null} nếu không có
 */
public record ProviderEventCommand(
        String eventId, String eventType, Kind kind, String providerRef, String failureCode) {

    public enum Kind {
        /** Đã thu tiền. */
        SUCCEEDED,
        /** Thẻ bị từ chối, khách còn thử lại được trên cùng lần thử (BD-14). */
        FAILED
    }

    public ProviderEventCommand {
        Preconditions.requireNotBlank(eventId, "eventId");
        Preconditions.requireNotBlank(eventType, "eventType");
        Preconditions.requireNonNull(kind, "kind");
        Preconditions.requireNotBlank(providerRef, "providerRef");
    }
}
