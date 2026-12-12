package com.strideshop.ordering.application.service;

import org.springframework.stereotype.Service;

import com.strideshop.ordering.application.port.driving.StartCardPaymentUseCase;
import com.strideshop.ordering.domain.exception.OrderNotPayableException;
import com.strideshop.ordering.domain.model.Order;
import com.strideshop.ordering.domain.model.OrderStatus;
import com.strideshop.ordering.domain.model.PaymentMethod;
import com.strideshop.payment.application.dto.PaymentAttemptView;
import com.strideshop.payment.application.port.driving.StartPaymentAttemptUseCase;

import lombok.RequiredArgsConstructor;

/**
 * Guest mở bước trả thẻ cho đơn vừa đặt (ORD-05). Phần của ordering là quyền xem đơn (cookie {@code
 * order_access}, {@link GuestOrderAccess}) và đơn còn chờ trả bằng thẻ; lần thử trả tiền do module
 * payment lo (ADR-0012), gọi cổng ngoài mọi transaction (G4.06).
 */
@Service
@RequiredArgsConstructor
public class StartCardPaymentService implements StartCardPaymentUseCase {

    private final GuestOrderAccess access;
    private final StartPaymentAttemptUseCase startPaymentAttempt;

    @Override
    public PaymentAttemptView start(String orderNumber, String accessToken) {
        Order order = access.open(orderNumber, accessToken);
        if (order.getPaymentMethod() != PaymentMethod.CARD
                || order.getStatus() != OrderStatus.PENDING_PAYMENT) {
            throw new OrderNotPayableException(order.getNumber().value());
        }
        return startPaymentAttempt.start(order.getId());
    }
}
