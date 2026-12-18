package com.strideshop.pricing.application.port.driving;

import com.strideshop.pricing.application.dto.ShippingPolicyView;

/** Điều kiện giao hàng đang áp dụng, đúng con số {@link QuotePriceUseCase} dùng để tính. */
public interface GetShippingPolicyUseCase {

    ShippingPolicyView get();
}
