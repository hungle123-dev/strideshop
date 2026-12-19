package com.strideshop.ordering.application.dto;

import java.time.Instant;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

import com.strideshop.common.application.dto.MoneyView;
import com.strideshop.common.domain.model.Email;
import com.strideshop.ordering.domain.model.Order;
import com.strideshop.ordering.domain.model.OrderLine;
import com.strideshop.ordering.domain.model.OrderStatus;
import com.strideshop.ordering.domain.model.PaymentMethod;
import com.strideshop.ordering.domain.model.ShippingAddress;
import com.strideshop.payment.application.dto.RefundStatus;

/**
 * Một đơn như lúc đặt cộng trạng thái hiện tại, cho trang xác nhận (M3 plan D-10), lịch sử đơn
 * (ORD-08) và tra cứu đơn ({@link #masked}, ORD-13).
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
        Address shippingAddress,
        List<Line> lines,
        MoneyView subtotal,
        MoneyView discount,
        MoneyView shippingFee,
        MoneyView total,
        List<StatusStep> statusHistory,
        RefundStatus refundStatus) {

    /** Đơn vào trạng thái {@code status} lúc {@code at}; ghi chú nội bộ không trả ra ngoài. */
    public record StatusStep(OrderStatus status, Instant at) {}

    /** Địa chỉ nhận; phần không bắt buộc là chuỗi rỗng. */
    public record Address(
            String fullName,
            String phone,
            String line1,
            String line2,
            String ward,
            String district,
            String province) {

        static Address from(ShippingAddress address) {
            return new Address(
                    address.fullName(),
                    address.phone(),
                    address.line1(),
                    address.line2(),
                    address.ward(),
                    address.district(),
                    address.province());
        }

        /**
         * BD-15: đủ để khách nhận ra đơn của mình, không đủ để người đoán được mã đơn và email biết
         * nhà ai. {@code Tran Thi Lan} → {@code T. T. Lan}; {@code 0901234567} → {@code
         * 09******67}; số nhà, đường, phường bỏ đi, chỉ giữ quận và tỉnh.
         */
        Address masked() {
            return new Address(
                    maskName(fullName), maskPhone(phone), "", "", "", district, province);
        }

        static String maskName(String fullName) {
            String[] words = fullName.strip().split("\\s+");
            String given = words[words.length - 1];
            String initials =
                    Arrays.stream(words, 0, words.length - 1)
                            .map(word -> word.charAt(0) + ".")
                            .collect(Collectors.joining(" "));
            return initials.isEmpty() ? given : initials + " " + given;
        }

        static String maskPhone(String phone) {
            if (phone.length() <= 4) {
                return "*".repeat(phone.length());
            }
            return phone.substring(0, 2)
                    + "*".repeat(phone.length() - 4)
                    + phone.substring(phone.length() - 2);
        }
    }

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
                Address.from(order.getShippingAddress()),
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

    /** Bản che dữ liệu cá nhân cho tra cứu bằng mã đơn và email (BD-15, ORD-13). */
    public OrderDetailView masked() {
        return new OrderDetailView(
                orderNumber,
                status,
                paymentMethod,
                placedAt,
                new Email(email).toString(),
                shippingAddress.masked(),
                lines,
                subtotal,
                discount,
                shippingFee,
                total,
                statusHistory,
                refundStatus);
    }
}
