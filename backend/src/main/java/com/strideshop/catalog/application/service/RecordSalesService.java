package com.strideshop.catalog.application.service;

import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.strideshop.catalog.application.port.driven.ColorwaySalesPort;
import com.strideshop.catalog.application.port.driving.RecordSalesUseCase;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class RecordSalesService implements RecordSalesUseCase {

    private final ColorwaySalesPort sales;

    @Override
    @Transactional
    public void sold(Map<UUID, Integer> quantities) {
        sales.add(quantities);
    }

    @Override
    @Transactional
    public void unsold(Map<UUID, Integer> quantities) {
        sales.add(
                quantities.entrySet().stream()
                        .collect(Collectors.toMap(Map.Entry::getKey, e -> -e.getValue())));
    }
}
