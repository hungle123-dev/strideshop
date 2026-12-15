package com.strideshop.customer.application.service;

import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.strideshop.customer.application.dto.AddressBookView;
import com.strideshop.customer.application.port.driven.AddressBookRepositoryPort;
import com.strideshop.customer.application.port.driving.AddressBookQueryUseCase;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class AddressBookQueryService implements AddressBookQueryUseCase {

    private final AddressBookRepositoryPort books;

    @Override
    @Transactional(readOnly = true)
    public AddressBookView get(UUID accountId) {
        return books.findByAccountId(accountId)
                .map(AddressBookView::of)
                .orElseGet(AddressBookView::empty);
    }
}
