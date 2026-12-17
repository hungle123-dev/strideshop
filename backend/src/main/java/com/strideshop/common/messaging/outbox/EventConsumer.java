package com.strideshop.common.messaging.outbox;

/**
 * Một bên nhận sự kiện qua outbox (ADR-0014). Mỗi bên nhận là một bean, làm đúng một việc: bên này
 * lỗi thì chỉ bên này được gọi lại.
 *
 * <p>Method xử lý chạy trong transaction do {@link EventDelivery} mở, cùng transaction với dấu "đã
 * xử lý". Ghi DB trong đó thì đúng một lần. Việc ngoài DB (gửi email) thì có thể lặp lại.
 */
public interface EventConsumer {

    /** Tên lưu trong {@code processed_event}: đổi tên là coi như một bên nhận mới. */
    String name();

    void subscribe(EventSubscriptions on);
}
