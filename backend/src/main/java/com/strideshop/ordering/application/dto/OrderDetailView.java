package com.strideshop.ordering.application.dto;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import com.strideshop.common.application.dto.MoneyView;
import com.strideshop.ordering.domain.model.Order;
import com.strideshop.ordering.domain.model.OrderLine;
import com.strideshop.ordering.domain.model.OrderStatus;
import com.strideshop.ordering.domain.model.PaymentMethod;
import com.strideshop.ordering.domain.model.ShippingAddress;
import com.strideshop.payment.application.dto.RefundStatus;

/**
 * Một đơn như lúc đặt cộng trạng thái hiện tại, cho trang xác nhận (M3 plan D-10) và lịch sử đơn
 * (ORD-08).
 *
 * @param refundStatus tiền của đơn đã huỷ đang được hoàn hay đã hoàn xong (ORD-09); {@code NONE}
 *     khi không có gì để hoàn
 */
public record OrderDetailView(
        String orderNumber,
        OrderStatus status,
        PaymentMethod paymentMethod,
        Instant placedAt,
        String email,
        ShippingAddress shippingAddress,
        List<Line> lines,
        MoneyView subtotal,
        MoneyView discount,
        MoneyView shippingFee,
        MoneyView total,
        List<StatusStep> statusHistory,
        RefundStatus refundStatus) {

    /** Đơn vào trạng thái {@code status} lúc {@code at}; ghi chú nội bộ không trả ra ngoài. */
    public record StatusStep(OrderStatus status, Instant at) {}

    public record Line(
            UUID skuId,
            String productName,
            String colorName,
            String sizeLabel,
            String imageUrl,
            MoneyView unitPrice,
            int quantity,
            MoneyView lineTotal) {

        static Line from(OrderLine line) {
            return new Line(
                    line.skuId(),
                    line.productName(),
                    line.colorName(),
                    line.sizeLabel(),
                    line.imageUrl(),
                    MoneyView.from(line.unitPrice()),
                    line.quantity(),
                    MoneyView.from(line.lineTotal()));
        }
    }

    public static OrderDetailView from(Order order, RefundStatus refundStatus) {
        return new OrderDetailView(
                order.getNumber().value(),
                order.getStatus(),
                order.getPaymentMethod(),
                order.getPlacedAt(),
                order.getEmail().value(),
                order.getShippingAddress(),
                order.getLines().stream().map(Line::from).toList(),
                MoneyView.from(order.getCharges().subtotal()),
                MoneyView.from(order.getCharges().discount()),
                MoneyView.from(order.getCharges().shippingFee()),
                MoneyView.from(order.getCharges().total()),
                order.getHistory().stream()
                        .map(change -> new StatusStep(change.to(), change.at()))
                        .toList(),
                refundStatus);
    }
}
