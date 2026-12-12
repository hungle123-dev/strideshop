package com.strideshop.ordering.application.service;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import org.springframework.stereotype.Service;

import com.strideshop.ordering.application.dto.PlaceOrderCommand;
import com.strideshop.ordering.application.dto.PlacedOrderView;
import com.strideshop.ordering.application.port.driven.OrderRepositoryPort;
import com.strideshop.ordering.application.port.driving.PlaceOrderUseCase;
import com.strideshop.ordering.domain.exception.PreviousOrderPaidException;
import com.strideshop.ordering.domain.exception.PreviousOrderPaymentPendingException;
import com.strideshop.ordering.domain.model.Order;
import com.strideshop.payment.application.port.driving.SettlePaymentUseCase;

import lombok.RequiredArgsConstructor;

/**
 * Đặt đơn (ORD-03, ORD-05, ORD-07; FR-CHK-01, BD-09). Một giỏ chỉ có một đơn chờ trả tiền: khách
 * quay lại bước 3 và đặt lại thì đơn mới thay đơn cũ.
 *
 * <p>Không mở transaction. Trước hết, với từng đơn cũ của giỏ, nhờ payment hỏi cổng và hủy lần thử
 * còn chờ ({@link SettlePaymentUseCase}) — gọi mạng nên phải ở ngoài transaction (G4.06). Chỉ khi
 * mọi đơn cũ đã chắc không thể nhận tiền mới sang {@link OrderPlacer}, nơi đóng đơn cũ và tạo đơn
 * mới trong cùng một transaction.
 */
@Service
@RequiredArgsConstructor
public class PlaceOrderService implements PlaceOrderUseCase {

    private final OrderRepositoryPort orders;
    private final SettlePaymentUseCase settlePayment;
    private final OrderPlacer placer;

    @Override
    public PlacedOrderView place(PlaceOrderCommand command) {
        List<UUID> superseded = new ArrayList<>();
        if (command.cartId() != null) {
            for (Order previous : orders.findPendingByCartId(command.cartId())) {
                switch (settlePayment.settle(previous.getId())) {
                    case CLOSABLE -> superseded.add(previous.getId());
                    // Khách vừa trả đơn cũ (webhook chưa tới): giỏ đã mua, không đặt lại.
                    case PAID -> throw new PreviousOrderPaidException(previous.getNumber().value());
                    // Cổng đang xử lý tiền của đơn cũ, hoặc cổng lỗi: chưa biết, khách thử lại.
                    case UNDECIDED ->
                            throw new PreviousOrderPaymentPendingException(
                                    previous.getNumber().value());
                }
            }
        }
        return placer.place(command, superseded);
    }
}
