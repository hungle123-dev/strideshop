package com.strideshop.customer.application.service;

import java.time.Clock;
import java.time.Instant;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.strideshop.customer.application.dto.AddressBookView;
import com.strideshop.customer.application.dto.EditAddressCommand;
import com.strideshop.customer.application.port.driven.AddressBookRepositoryPort;
import com.strideshop.customer.application.port.driving.EditAddressUseCase;
import com.strideshop.customer.domain.model.AddressBook;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class EditAddressService implements EditAddressUseCase {

    private final AddressBookRepositoryPort books;
    private final Clock clock;

    @Override
    @Transactional
    public AddressBookView execute(EditAddressCommand command) {
        Instant now = Instant.now(clock);
        AddressBook book = books.lockOrOpen(command.accountId(), now);
        book.edit(command.addressId(), command.details(), command.makeDefault(), now);
        return AddressBookView.of(books.save(book));
    }
}
