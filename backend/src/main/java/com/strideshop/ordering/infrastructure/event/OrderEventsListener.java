package com.strideshop.ordering.infrastructure.event;

import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import com.strideshop.cart.application.port.driving.RemovePurchasedItemsUseCase;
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
 *   <li>{@code AFTER_COMMIT}: chỉ chạy khi đơn đã thật sự lưu; rollback thì không đụng giỏ, không
 *       gửi mail.
 *   <li>{@code @Async} (REV-03): chạy trên thread khác, response không chờ. Bước sau commit của
 *       thread đặt đơn <b>vẫn giữ kết nối DB của đơn</b>; mở transaction thứ hai ngay ở đó là một
 *       request cần hai kết nối, và khi số đơn cùng lúc bằng cỡ pool thì tất cả chờ nhau. Trên
 *       thread riêng, kết nối của đơn được trả ngay, mỗi thread chỉ cần một kết nối.
 *   <li>{@code REQUIRES_NEW}: Spring bắt listener {@code AFTER_COMMIT} có {@code @Transactional}
 *       phải dùng giá trị này. Trên thread mới chưa có transaction nào, nên nó chỉ đơn giản là mở
 *       một transaction.
 *   <li>Lỗi ở đây (giỏ đang bị sửa ở tab khác → 409, …) không làm hỏng đơn: Spring ghi log rồi bỏ
 *       qua, request đặt đơn / webhook vẫn thành công. Giỏ còn lại thì khách tự xóa; mất event khi
 *       app chết giữa chừng là giới hạn đã biết tới khi có outbox (M6, TD-02).
 * </ul>
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class OrderEventsListener {

    private final RemovePurchasedItemsUseCase purchasedItems;
    private final SendOrderConfirmationUseCase sendConfirmation;

    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void onPlaced(OrderPlacedEvent event) {
        if (event.isCashOnDelivery()) {
            log.info("order.confirmed number={} via=COD", event.orderNumber());
            purchasedItems.remove(event.cartId(), event.quantities());
            sendConfirmation.send(event.orderId());
        }
    }

    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void onPaid(OrderPaidEvent event) {
        purchasedItems.remove(event.cartId(), event.quantities());
        sendConfirmation.send(event.orderId());
    }
}
