package com.strideshop.ordering.infrastructure.restapi;

import jakarta.validation.Valid;

import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.strideshop.common.web.response.UIApiResponse;
import com.strideshop.ordering.application.port.driving.LookUpOrderUseCase;
import com.strideshop.ordering.infrastructure.restapi.uidto.OrderLookupRequest;
import com.strideshop.ordering.infrastructure.restapi.uidto.response.OrderDetailResponse;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;

/**
 * Tra cứu đơn không cần đăng nhập (ORD-13; FR-ORD-05, BD-15). Không cần tài khoản nên nginx giới
 * hạn số lần mỗi phút theo IP (M6 plan D-8): mã đơn có thứ tự, đoán được.
 */
@Tag(name = "Orders")
@RestController
@RequestMapping("/api/v1/orders/lookup")
@RequiredArgsConstructor
public class OrderLookupController {

    private final LookUpOrderUseCase lookUpOrder;

    @Operation(
            summary =
                    "Xem đơn bằng mã đơn và email lúc đặt; số điện thoại, địa chỉ, email đã che."
                            + " Sai mã, sai email hay không có đơn đều là cùng một 404")
    @PostMapping
    public ResponseEntity<UIApiResponse<OrderDetailResponse>> lookUp(
            @Valid @RequestBody OrderLookupRequest request) {
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(
                        UIApiResponse.of(
                                OrderDetailResponse.from(
                                        lookUpOrder.lookUp(
                                                request.orderNumber(), request.email()))));
    }
}
