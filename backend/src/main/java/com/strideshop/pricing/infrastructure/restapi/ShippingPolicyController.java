package com.strideshop.pricing.infrastructure.restapi;

import java.time.Duration;

import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.strideshop.common.web.response.UIApiResponse;
import com.strideshop.pricing.application.port.driving.GetShippingPolicyUseCase;
import com.strideshop.pricing.infrastructure.restapi.uidto.response.ShippingPolicyResponse;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;

@Tag(name = "Checkout")
@RestController
@RequestMapping("/api/v1/checkout")
@RequiredArgsConstructor
public class ShippingPolicyController {

    /** Chỉ đổi khi deploy lại với cấu hình mới; giữ 5 phút như cây danh mục. */
    static final CacheControl POLICY_CACHE =
            CacheControl.maxAge(Duration.ofMinutes(5)).cachePublic();

    private final GetShippingPolicyUseCase shippingPolicy;

    @Operation(
            summary =
                    "Phí giao hàng tiêu chuẩn và mức miễn phí, để web hiển thị đúng con số server"
                            + " tính. Thành viên luôn miễn phí")
    @GetMapping("/shipping-policy")
    public ResponseEntity<UIApiResponse<ShippingPolicyResponse>> get() {
        return ResponseEntity.ok()
                .cacheControl(POLICY_CACHE)
                .body(UIApiResponse.of(ShippingPolicyResponse.from(shippingPolicy.get())));
    }
}
