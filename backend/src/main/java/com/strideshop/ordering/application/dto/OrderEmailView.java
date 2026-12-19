package com.strideshop.ordering.application.dto;

import java.util.List;

import com.strideshop.common.application.dto.MoneyView;
import com.strideshop.ordering.domain.model.Order;
import com.strideshop.ordering.domain.model.OrderLine;

/**
 * Phần không đổi của một đơn, để module {@code notification} viết email (NOTI-01). Chỉ có những gì
 * chép vào đơn lúc đặt (người nhận, hàng, tiền): đọc lúc nào cũng như lúc sự kiện xảy ra. Trạng
 * thái, mã vận đơn, có hoàn tiền không thì email lấy từ chính sự kiện (M6 plan D-5), không ở đây.
 *
 * <p>Đi qua ranh giới module nên chỉ mang kiểu thường (docs/14 §2).
 *
 * @param forAccount đơn của tài khoản: link trong email mở trang đơn trong tài khoản; không thì mở
 *     trang tra cứu (ORD-13)
 * @param paymentMethod {@code COD} hoặc {@code CARD}
 */
public record OrderEmailView(
        String orderNumber,
        String email,
        String recipientName,
        boolean forAccount,
        String paymentMethod,
        List<Line> lines,
        MoneyView subtotal,
        MoneyView discount,
        MoneyView shippingFee,
        MoneyView total) {

    public record Line(
            String productName,
            String colorName,
            String sizeLabel,
            int quantity,
            MoneyView lineTotal) {

        static Line from(OrderLine line) {
            return new Line(
                    line.productName(),
                    line.colorName(),
                    line.sizeLabel(),
                    line.quantity(),
                    MoneyView.from(line.lineTotal()));
        }
    }

    public static OrderEmailView from(Order order) {
        return new OrderEmailView(
                order.getNumber().value(),
                order.getEmail().value(),
                order.getShippingAddress().fullName(),
                order.getCustomerId() != null,
                order.getPaymentMethod().name(),
                order.getLines().stream().map(Line::from).toList(),
                MoneyView.from(order.getCharges().subtotal()),
                MoneyView.from(order.getCharges().discount()),
                MoneyView.from(order.getCharges().shippingFee()),
                MoneyView.from(order.getCharges().total()));
    }
}
