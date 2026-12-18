package com.strideshop.common.messaging.outbox;

/**
 * Một bên nhận sự kiện qua outbox (ADR-0014). Mỗi bên nhận là một bean, làm đúng một việc: bên này
 * lỗi thì chỉ bên này được gọi lại.
 *
 * <p>Method xử lý chạy trong transaction do {@link EventDelivery} mở, cùng transaction với dấu "đã
 * xử lý". Ghi DB trong đó thì đúng một lần. Việc ngoài DB (gửi email) thì có thể lặp lại.
 */
public interface EventConsumer {

    /**
     * Tên lưu trong {@code processed_event} và là tên queue: đổi tên là coi như một bên nhận mới.
     * Bỏ hay đổi tên một bên nhận thì phải xóa queue cũ trên RabbitMQ, không thì tin dồn mãi ở đó.
     */
    String name();

    void subscribe(EventSubscriptions on);
}
