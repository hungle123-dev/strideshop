package com.strideshop.pricing.infrastructure.restapi.uidto.response;

import com.strideshop.common.application.dto.MoneyView;
import com.strideshop.pricing.application.dto.ShippingPolicyView;

/** Điều kiện giao hàng tiêu chuẩn; thành viên luôn miễn phí (FR-CHK-10). */
public record ShippingPolicyResponse(MoneyView flatFee, MoneyView freeThreshold) {

    public static ShippingPolicyResponse from(ShippingPolicyView view) {
        return new ShippingPolicyResponse(view.flatFee(), view.freeThreshold());
    }
}
