package com.strideshop.customer.application.service;

import java.time.Clock;
import java.time.Instant;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.strideshop.customer.application.dto.AddressBookView;
import com.strideshop.customer.application.dto.RemoveAddressCommand;
import com.strideshop.customer.application.port.driven.AddressBookRepositoryPort;
import com.strideshop.customer.application.port.driving.RemoveAddressUseCase;
import com.strideshop.customer.domain.model.AddressBook;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
@RequiredArgsConstructor
public class RemoveAddressService implements RemoveAddressUseCase {

    private final AddressBookRepositoryPort books;
    private final Clock clock;

    @Override
    @Transactional
    public AddressBookView execute(RemoveAddressCommand command) {
        Instant now = Instant.now(clock);
        AddressBook book = books.lockOrOpen(command.accountId(), now);
        book.remove(command.addressId(), now);
        AddressBook saved = books.save(book);
        log.info("address.removed account={} address={}", command.accountId(), command.addressId());
        return AddressBookView.of(saved);
    }
}
