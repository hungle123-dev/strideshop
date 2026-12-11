package com.strideshop.pricing.domain.service;

import com.strideshop.pricing.domain.model.PriceBreakdown;
import com.strideshop.pricing.domain.model.PricingContext;

/**
 * Một bước tính giá, chạy nối tiếp trong {@link PriceCalculator}. Thêm loại khuyến mãi là thêm một
 * rule, không sửa calculator.
 */
@FunctionalInterface
public interface PricingRule {

    void apply(PricingContext context, PriceBreakdown.Accumulator breakdown);
}
