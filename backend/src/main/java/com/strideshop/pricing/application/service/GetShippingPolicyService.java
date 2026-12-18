package com.strideshop.pricing.application.service;

import org.springframework.stereotype.Service;

import com.strideshop.common.application.dto.MoneyView;
import com.strideshop.pricing.application.dto.ShippingPolicyView;
import com.strideshop.pricing.application.port.driving.GetShippingPolicyUseCase;
import com.strideshop.pricing.domain.model.ShippingPolicy;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class GetShippingPolicyService implements GetShippingPolicyUseCase {

    private final ShippingPolicy policy;

    @Override
    public ShippingPolicyView get() {
        return new ShippingPolicyView(
                MoneyView.from(policy.flatFee()), MoneyView.from(policy.freeThreshold()));
    }
}
