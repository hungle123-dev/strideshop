package com.strideshop.customer.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.strideshop.customer.application.dto.AddAddressCommand;
import com.strideshop.customer.application.dto.AddressBookView;
import com.strideshop.customer.application.dto.AddressView;
import com.strideshop.customer.application.dto.EditAddressCommand;
import com.strideshop.customer.application.dto.RemoveAddressCommand;
import com.strideshop.customer.application.port.driven.AddressBookRepositoryPort;
import com.strideshop.customer.domain.exception.AddressNotFoundException;
import com.strideshop.customer.domain.model.Address;
import com.strideshop.customer.domain.model.AddressBook;
import com.strideshop.customer.domain.model.AddressDetails;

/**
 * CUS-01 use cases with a mocked port: every write locks the book first, every reply is the book.
 */
class AddressBookServicesTest {

    private static final Instant NOW = Instant.parse("2026-12-15T00:00:00Z");
    private static final Clock CLOCK = Clock.fixed(NOW, ZoneOffset.UTC);
    private static final UUID ACCOUNT = UUID.randomUUID();

    private AddressBookRepositoryPort books;
    private AddressBook book;

    @BeforeEach
    void setUp() {
        books = mock(AddressBookRepositoryPort.class);
        book = AddressBook.open(ACCOUNT, NOW);
        when(books.lockOrOpen(ACCOUNT, NOW)).thenReturn(book);
        when(books.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
    }

    @Test
    void query_withoutBook_isEmpty_withTheLimit() {
        when(books.findByAccountId(ACCOUNT)).thenReturn(Optional.empty());

        AddressBookView view = new AddressBookQueryService(books).get(ACCOUNT);

        assertThat(view.addresses()).isEmpty();
        assertThat(view.maxAddresses()).isEqualTo(10);
    }

    @Test
    void query_putsTheDefaultFirst_thenTheOrderAdded() {
        Address an = book.add(details("An"), false, NOW);
        Address binh = book.add(details("Binh"), false, NOW);
        Address chi = book.add(details("Chi"), true, NOW);
        when(books.findByAccountId(ACCOUNT)).thenReturn(Optional.of(book));

        AddressBookView view = new AddressBookQueryService(books).get(ACCOUNT);

        assertThat(view.addresses())
                .extracting(AddressView::id, AddressView::isDefault)
                .containsExactly(
                        org.assertj.core.groups.Tuple.tuple(chi.getId(), true),
                        org.assertj.core.groups.Tuple.tuple(an.getId(), false),
                        org.assertj.core.groups.Tuple.tuple(binh.getId(), false));
    }

    @Test
    void add_locksTheBook_savesIt_andReturnsIt() {
        AddressBookView view =
                new AddAddressService(books, CLOCK)
                        .execute(new AddAddressCommand(ACCOUNT, details("An"), false));

        assertThat(view.addresses())
                .singleElement()
                .satisfies(
                        a -> {
                            assertThat(a.fullName()).isEqualTo("An");
                            assertThat(a.phone()).isEqualTo("0901234567");
                            assertThat(a.isDefault()).isTrue();
                        });
        verify(books).lockOrOpen(ACCOUNT, NOW);
        verify(books).save(book);
    }

    @Test
    void edit_canMakeAnAddressTheDefault() {
        book.add(details("An"), false, NOW);
        Address binh = book.add(details("Binh"), false, NOW);

        AddressBookView view =
                new EditAddressService(books, CLOCK)
                        .execute(
                                new EditAddressCommand(
                                        ACCOUNT, binh.getId(), details("Binh 2"), true));

        assertThat(view.addresses().getFirst().id()).isEqualTo(binh.getId());
        assertThat(view.addresses().getFirst().fullName()).isEqualTo("Binh 2");
        verify(books).save(book);
    }

    @Test
    void remove_unknownAddress_isNotFound_andNothingIsSaved() {
        RemoveAddressService remove = new RemoveAddressService(books, CLOCK);

        assertThatThrownBy(
                        () -> remove.execute(new RemoveAddressCommand(ACCOUNT, UUID.randomUUID())))
                .isInstanceOf(AddressNotFoundException.class);
        verify(books, never()).save(any());
    }

    @Test
    void remove_returnsWhatIsLeft() {
        Address an = book.add(details("An"), false, NOW);
        Address binh = book.add(details("Binh"), false, NOW);

        AddressBookView view =
                new RemoveAddressService(books, CLOCK)
                        .execute(new RemoveAddressCommand(ACCOUNT, an.getId()));

        assertThat(view.addresses())
                .singleElement()
                .satisfies(
                        a -> {
                            assertThat(a.id()).isEqualTo(binh.getId());
                            assertThat(a.isDefault()).isTrue();
                        });
    }

    private static AddressDetails details(String name) {
        return new AddressDetails(name, "0901234567", "1 Le Loi", "", "", "", "HCM");
    }
}
