package com.strideshop.pricing.application.dto;

import com.strideshop.common.application.dto.MoneyView;

/**
 * Điều kiện giao hàng tiêu chuẩn để web hiển thị (REV-07, U-12): một nguồn sự thật, không chép số
 * sang web. Thành viên luôn được miễn phí (FR-CHK-10).
 *
 * @param flatFee phí khi chưa đủ điều kiện miễn phí
 * @param freeThreshold tạm tính (sau giảm giá) từ mức này thì miễn phí
 */
public record ShippingPolicyView(MoneyView flatFee, MoneyView freeThreshold) {}
