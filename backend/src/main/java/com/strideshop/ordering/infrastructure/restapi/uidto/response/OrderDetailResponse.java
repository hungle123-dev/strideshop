package com.strideshop.ordering.infrastructure.restapi.uidto.response;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import com.strideshop.common.application.dto.MoneyView;
import com.strideshop.ordering.application.dto.OrderDetailView;
import com.strideshop.ordering.domain.model.OrderStatus;
import com.strideshop.ordering.domain.model.PaymentMethod;
import com.strideshop.ordering.domain.model.ShippingAddress;

/** Chi tiết đơn cho trang xác nhận (docs/06 §4.3, M3 plan D-10). */
public record OrderDetailResponse(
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
        MoneyView total) {

    /** Phần không bắt buộc là chuỗi rỗng, không {@code null}. */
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

        static Line from(OrderDetailView.Line line) {
            return new Line(
                    line.skuId(),
                    line.productName(),
                    line.colorName(),
                    line.sizeLabel(),
                    line.imageUrl(),
                    line.unitPrice(),
                    line.quantity(),
                    line.lineTotal());
        }
    }

    public static OrderDetailResponse from(OrderDetailView view) {
        return new OrderDetailResponse(
                view.orderNumber(),
                view.status(),
                view.paymentMethod(),
                view.placedAt(),
                view.email(),
                Address.from(view.shippingAddress()),
                view.lines().stream().map(Line::from).toList(),
                view.subtotal(),
                view.discount(),
                view.shippingFee(),
                view.total());
    }
}
