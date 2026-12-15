package com.strideshop.ordering.infrastructure.restapi.uidto.response;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import com.strideshop.common.application.dto.MoneyView;
import com.strideshop.ordering.application.dto.OrderDetailView;
import com.strideshop.ordering.domain.model.OrderStatus;
import com.strideshop.ordering.domain.model.PaymentMethod;
import com.strideshop.ordering.domain.model.ShippingAddress;
import com.strideshop.payment.application.dto.RefundStatus;

/**
 * Chi tiết đơn cho trang xác nhận (docs/06 §4.3, M3 plan D-10) và lịch sử đơn (ORD-08). {@code
 * refundStatus}: đơn đã huỷ đang hoàn tiền ({@code PENDING}) hay đã hoàn ({@code REFUNDED},
 * ORD-09).
 */
public record OrderDetailResponse(
        String orderNumber,
        OrderStatus status,
        PaymentMethod paymentMethod,
        Instant placedAt,
        String email,
        ShippingAddressResponse shippingAddress,
        List<OrderLineResponse> lines,
        MoneyView subtotal,
        MoneyView discount,
        MoneyView shippingFee,
        MoneyView total,
        List<StatusStepResponse> statusHistory,
        RefundStatus refundStatus) {

    /** Các trạng thái đơn đã qua, cũ nhất trước. */
    public record StatusStepResponse(OrderStatus status, Instant at) {}

    /**
     * Phần không bắt buộc là chuỗi rỗng, không {@code null}. Tên riêng (không phải {@code Address})
     * để OpenAPI không gộp nhầm với {@code PlaceOrderRequest.Address}.
     */
    public record ShippingAddressResponse(
            String fullName,
            String phone,
            String line1,
            String line2,
            String ward,
            String district,
            String province) {

        static ShippingAddressResponse from(ShippingAddress address) {
            return new ShippingAddressResponse(
                    address.fullName(),
                    address.phone(),
                    address.line1(),
                    address.line2(),
                    address.ward(),
                    address.district(),
                    address.province());
        }
    }

    public record OrderLineResponse(
            UUID skuId,
            String productName,
            String colorName,
            String sizeLabel,
            String imageUrl,
            MoneyView unitPrice,
            int quantity,
            MoneyView lineTotal) {

        static OrderLineResponse from(OrderDetailView.Line line) {
            return new OrderLineResponse(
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
                ShippingAddressResponse.from(view.shippingAddress()),
                view.lines().stream().map(OrderLineResponse::from).toList(),
                view.subtotal(),
                view.discount(),
                view.shippingFee(),
                view.total(),
                view.statusHistory().stream()
                        .map(step -> new StatusStepResponse(step.status(), step.at()))
                        .toList(),
                view.refundStatus());
    }
}
