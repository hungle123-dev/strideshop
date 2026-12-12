package com.strideshop.ordering.application.port.driven;

import java.time.Instant;

/**
 * Sổ các sự kiện cổng thanh toán đã xử lý (FR-CHK-08). Cổng gửi mỗi sự kiện ít nhất một lần, có khi
 * nhiều lần, có khi hai lần cùng lúc.
 */
public interface ProcessedWebhookEventPort {

    /**
     * Ghi {@code eventId} là đã xử lý. Phải chạy trong transaction của chính thao tác xử lý:
     * rollback thì dòng ghi cũng mất và lần gửi lại được xử lý lại.
     *
     * @return {@code true} nếu đây là lần đầu; {@code false} nếu đã có (đã xử lý xong, hoặc một
     *     transaction khác vừa ghi và đã commit — lệnh chờ transaction đó xong rồi mới trả lời)
     */
    boolean markProcessed(String eventId, String eventType, Instant processedAt);
}
