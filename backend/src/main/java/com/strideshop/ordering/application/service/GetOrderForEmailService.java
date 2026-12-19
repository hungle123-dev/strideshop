package com.strideshop.ordering.application.service;

import java.util.Optional;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.strideshop.ordering.application.dto.OrderEmailView;
import com.strideshop.ordering.application.port.driven.OrderRepositoryPort;
import com.strideshop.ordering.application.port.driving.GetOrderForEmailUseCase;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class GetOrderForEmailService implements GetOrderForEmailUseCase {

    private final OrderRepositoryPort orders;

    @Override
    @Transactional(readOnly = true)
    public Optional<OrderEmailView> get(UUID orderId) {
        return orders.findById(orderId).map(OrderEmailView::from);
    }
}
