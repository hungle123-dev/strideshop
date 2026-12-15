package com.strideshop.ordering.application.service;

import java.util.List;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.strideshop.ordering.application.dto.StaffOrderFilter;
import com.strideshop.ordering.application.dto.StaffOrderSummaryView;
import com.strideshop.ordering.application.port.driven.StaffOrderReadPort;
import com.strideshop.ordering.application.port.driving.ListStaffOrdersUseCase;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class ListStaffOrdersService implements ListStaffOrdersUseCase {

    private final StaffOrderReadPort orders;

    @Override
    @Transactional(readOnly = true)
    public Page<StaffOrderSummaryView> list(StaffOrderFilter filter, int page, int size) {
        PageRequest request = PageRequest.of(page, size);
        long total = orders.count(filter);
        List<StaffOrderSummaryView> content =
                request.getOffset() < total
                        ? orders.findPage(filter, request.getOffset(), size)
                        : List.of();
        return new PageImpl<>(content, request, total);
    }
}
