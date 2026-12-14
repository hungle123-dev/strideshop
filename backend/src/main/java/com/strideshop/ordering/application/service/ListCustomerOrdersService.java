package com.strideshop.ordering.application.service;

import java.util.List;
import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.strideshop.ordering.application.dto.OrderSummaryView;
import com.strideshop.ordering.application.port.driven.OrderHistoryReadPort;
import com.strideshop.ordering.application.port.driving.ListCustomerOrdersUseCase;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class ListCustomerOrdersService implements ListCustomerOrdersUseCase {

    private final OrderHistoryReadPort history;

    @Override
    @Transactional(readOnly = true)
    public Page<OrderSummaryView> list(UUID customerId, int page, int size) {
        PageRequest request = PageRequest.of(page, size);
        long total = history.count(customerId);
        List<OrderSummaryView> content =
                request.getOffset() < total
                        ? history.findPage(customerId, request.getOffset(), size)
                        : List.of();
        return new PageImpl<>(content, request, total);
    }
}
