package com.strideshop.ordering.infrastructure.restapi;

import java.net.URI;

import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;

import com.strideshop.common.web.response.UIApiResponse;
import com.strideshop.ordering.application.dto.PlacedOrderView;
import com.strideshop.ordering.infrastructure.restapi.uidto.response.PlacedOrderResponse;

/**
 * Response của {@code POST /checkout/orders}. Một chỗ dựng duy nhất cho hai nơi dùng: controller
 * trả cho khách, và {@link PlacedOrderReceiptAdapter} lưu để trả lại khi khách gửi lại cùng key.
 */
final class PlacedOrderReply {

    private PlacedOrderReply() {}

    static ResponseEntity<UIApiResponse<PlacedOrderResponse>> of(
            PlacedOrderView order, OrderAccessCookie accessCookie) {
        ResponseEntity.BodyBuilder created =
                ResponseEntity.created(URI.create("/api/v1/checkout/orders/" + order.orderNumber()))
                        .cacheControl(CacheControl.noStore())
                        .contentType(MediaType.APPLICATION_JSON);
        if (order.accessToken() != null) {
            created.header(
                    HttpHeaders.SET_COOKIE, accessCookie.issue(order.accessToken()).toString());
        }
        return created.body(UIApiResponse.of(PlacedOrderResponse.from(order)));
    }
}
