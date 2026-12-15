package com.strideshop.customer.application.service;

import java.time.Clock;
import java.time.Instant;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.strideshop.customer.application.dto.AddAddressCommand;
import com.strideshop.customer.application.dto.AddressBookView;
import com.strideshop.customer.application.port.driven.AddressBookRepositoryPort;
import com.strideshop.customer.application.port.driving.AddAddressUseCase;
import com.strideshop.customer.domain.model.Address;
import com.strideshop.customer.domain.model.AddressBook;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
@RequiredArgsConstructor
public class AddAddressService implements AddAddressUseCase {

    private final AddressBookRepositoryPort books;
    private final Clock clock;

    @Override
    @Transactional
    public AddressBookView execute(AddAddressCommand command) {
        Instant now = Instant.now(clock);
        AddressBook book = books.lockOrOpen(command.accountId(), now);
        Address added = book.add(command.details(), command.makeDefault(), now);
        AddressBook saved = books.save(book);
        log.info("address.added account={} address={}", command.accountId(), added.getId());
        return AddressBookView.of(saved);
    }
}
