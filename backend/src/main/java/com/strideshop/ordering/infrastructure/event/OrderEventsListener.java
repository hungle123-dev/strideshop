package com.strideshop.ordering.infrastructure.event;

import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import com.strideshop.cart.application.port.driving.ClearCartUseCase;
import com.strideshop.ordering.application.port.driving.SendOrderConfirmationUseCase;
import com.strideshop.ordering.domain.event.OrderPaidEvent;
import com.strideshop.ordering.domain.event.OrderPlacedEvent;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Phản ứng phụ khi đơn đã chắc chắn: COD vừa đặt, thẻ vừa trả (TD-10, D-6, BD-13). Nằm ở {@code
 * ordering} chứ không ở {@code cart}: {@code ordering} đã gọi {@code cart.application}, {@code
 * cart} nghe ngược event của {@code ordering} thì hai module phụ thuộc vòng.
 *
 * <ul>
 *   <li>{@code AFTER_COMMIT}: chỉ chạy khi đơn đã thật sự lưu; rollback thì không xóa giỏ, không
 *       gửi mail. Chạy cùng thread, trước khi response trả về.
 *   <li>{@code REQUIRES_NEW}: lúc này transaction của đơn đã commit nhưng vẫn còn gắn với thread;
 *       ghi DB mà nhập vào nó thì không bao giờ được commit. Spring bắt listener có
 *       {@code @Transactional} phải dùng {@code REQUIRES_NEW}.
 *   <li>Lỗi ở đây (giỏ đang bị sửa ở tab khác → 409, …) không làm hỏng đơn: Spring ghi log rồi bỏ
 *       qua, request đặt đơn / webhook vẫn thành công. Giỏ còn lại thì khách tự xóa; mất event khi
 *       app chết giữa chừng là giới hạn đã biết tới khi có outbox (M6, TD-02).
 * </ul>
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class OrderEventsListener {

    private final ClearCartUseCase clearCart;
    private final SendOrderConfirmationUseCase sendConfirmation;

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void onPlaced(OrderPlacedEvent event) {
        if (event.isCashOnDelivery()) {
            log.info("order.confirmed number={} via=COD", event.orderNumber());
            clearCart.clear(event.cartId());
            sendConfirmation.send(event.orderId());
        }
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void onPaid(OrderPaidEvent event) {
        clearCart.clear(event.cartId());
        sendConfirmation.send(event.orderId());
    }
}
