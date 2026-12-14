package com.strideshop.ordering.application.service;

import org.springframework.stereotype.Service;

import com.strideshop.ordering.application.dto.OrderViewer;
import com.strideshop.ordering.application.port.driving.StartCardPaymentUseCase;
import com.strideshop.ordering.domain.exception.OrderNotPayableException;
import com.strideshop.ordering.domain.model.Order;
import com.strideshop.ordering.domain.model.OrderStatus;
import com.strideshop.ordering.domain.model.PaymentMethod;
import com.strideshop.payment.application.dto.PaymentAttemptView;
import com.strideshop.payment.application.port.driving.StartPaymentAttemptUseCase;

import lombok.RequiredArgsConstructor;

/**
 * Khách mở bước trả thẻ cho đơn vừa đặt (ORD-05). Phần của ordering là quyền mở đơn ({@link
 * OrderAccess}) và đơn còn chờ trả bằng thẻ; lần thử trả tiền do module payment lo (ADR-0012), gọi
 * cổng ngoài mọi transaction (G4.06).
 */
@Service
@RequiredArgsConstructor
public class StartCardPaymentService implements StartCardPaymentUseCase {

    private final OrderAccess access;
    private final StartPaymentAttemptUseCase startPaymentAttempt;

    @Override
    public PaymentAttemptView start(String orderNumber, OrderViewer viewer) {
        Order order = access.open(orderNumber, viewer);
        if (order.getPaymentMethod() != PaymentMethod.CARD
                || order.getStatus() != OrderStatus.PENDING_PAYMENT) {
            throw new OrderNotPayableException(order.getNumber().value());
        }
        return startPaymentAttempt.start(order.getId());
    }
}
