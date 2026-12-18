package com.strideshop.ordering.infrastructure.restapi.uidto.response;

import java.util.List;
import java.util.UUID;

import com.strideshop.common.application.dto.MoneyView;
import com.strideshop.ordering.application.dto.CheckoutLineView;
import com.strideshop.ordering.application.dto.CheckoutQuoteView;
import com.strideshop.ordering.domain.model.ShippingMethod;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * Bản tính tiền checkout (docs/06 §4.3): {@code total = subtotal - discount + shippingFee}. Đặt đơn
 * gửi lại {@code total} và {@code cartVersion}: hai điều kiện khách đã thấy (BD-12, REV-07).
 */
public record CheckoutQuoteResponse(
        List<CheckoutLineResponse> lines,
        ShippingMethod shippingMethod,
        MoneyView subtotal,
        MoneyView discount,
        MoneyView shippingFee,
        MoneyView total,
        long cartVersion) {

    public static CheckoutQuoteResponse from(CheckoutQuoteView view) {
        return new CheckoutQuoteResponse(
                view.lines().stream().map(CheckoutLineResponse::from).toList(),
                view.shippingMethod(),
                view.subtotal(),
                view.discount(),
                view.shippingFee(),
                view.total(),
                view.cartVersion());
    }

    public record CheckoutLineResponse(
            UUID skuId,
            String productName,
            String colorName,
            String sizeLabel,
            @Schema(nullable = true) String imageUrl,
            MoneyView unitPrice,
            int quantity,
            MoneyView lineTotal) {

        static CheckoutLineResponse from(CheckoutLineView view) {
            return new CheckoutLineResponse(
                    view.skuId(),
                    view.productName(),
                    view.colorName(),
                    view.sizeLabel(),
                    view.imageUrl(),
                    view.unitPrice(),
                    view.quantity(),
                    view.lineTotal());
        }
    }
}
