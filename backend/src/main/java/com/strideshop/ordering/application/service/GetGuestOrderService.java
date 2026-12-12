package com.strideshop.ordering.application.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.strideshop.ordering.application.dto.OrderDetailView;
import com.strideshop.ordering.application.port.driving.GetGuestOrderUseCase;

import lombok.RequiredArgsConstructor;

/** Trang xác nhận đơn của guest (M3 plan D-10); quyền xem kiểm ở {@link GuestOrderAccess}. */
@Service
@RequiredArgsConstructor
public class GetGuestOrderService implements GetGuestOrderUseCase {

    private final GuestOrderAccess access;

    @Override
    @Transactional(readOnly = true)
    public OrderDetailView get(String orderNumber, String accessToken) {
        return OrderDetailView.from(access.open(orderNumber, accessToken));
    }
}
