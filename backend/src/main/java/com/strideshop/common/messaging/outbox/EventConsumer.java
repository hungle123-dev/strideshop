package com.strideshop.common.messaging.outbox;

/**
 * Một bên nhận sự kiện qua outbox (ADR-0014). Mỗi bên nhận là một bean, làm đúng một việc: bên này
 * lỗi thì chỉ bên này được gọi lại.
 *
 * <p>Method xử lý chạy trong transaction do {@link EventDelivery} mở, cùng transaction với dấu "đã
 * xử lý". Ghi DB trong đó thì đúng một lần. Bên nhận làm việc ngoài DB (gửi email) thì khai báo
 * {@link #worksOutsideDatabase}: chạy ngoài transaction, có thể lặp lại.
 */
public interface EventConsumer {

    /**
     * Tên lưu trong {@code processed_event} và là tên queue: đổi tên là coi như một bên nhận mới.
     * Bỏ hay đổi tên một bên nhận thì phải xóa queue cũ trên RabbitMQ, không thì tin dồn mãi ở đó.
     */
    String name();

    void subscribe(EventSubscriptions on);

    /**
     * {@code true}: việc của bên này nằm ngoài DB (gửi email). {@link EventDelivery} không mở
     * transaction quanh nó và ghi dấu "đã xử lý" sau khi xong (REV-07, A-2). Use case nó gọi tự mở
     * transaction ngắn nếu cần đọc DB.
     */
    default boolean worksOutsideDatabase() {
        return false;
    }
}
