package com.strideshop.customer.domain.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.util.UUID;
import java.util.stream.IntStream;

import org.junit.jupiter.api.Test;

import com.strideshop.customer.domain.exception.AddressBookFullException;
import com.strideshop.customer.domain.exception.AddressNotFoundException;

/** FR-ACC-05: at most 10 addresses; exactly one default while the book is not empty. */
class AddressBookTest {

    private static final Instant T0 = Instant.parse("2026-12-15T00:00:00Z");
    private static final Instant T1 = T0.plusSeconds(60);

    private final AddressBook book = AddressBook.open(UUID.randomUUID(), T0);

    @Test
    void newBook_isEmpty_withoutDefault() {
        assertThat(book.getAddresses()).isEmpty();
        assertThat(book.getDefaultAddressId()).isNull();
        assertThat(book.getUpdatedAt()).isEqualTo(T0);
        assertThat(book.getId()).isEqualTo(book.getAccountId());
    }

    @Test
    void firstAddress_becomesDefault_evenWhenNotAsked() {
        Address first = book.add(details("An"), false, T1);

        assertThat(book.getDefaultAddressId()).isEqualTo(first.getId());
        assertThat(book.isDefault(first)).isTrue();
        assertThat(first.getCreatedAt()).isEqualTo(T1);
        assertThat(book.getUpdatedAt()).isEqualTo(T1);
    }

    @Test
    void laterAddresses_keepTheDefault_unlessAsked() {
        Address first = book.add(details("An"), false, T0);
        Address second = book.add(details("Binh"), false, T0);
        assertThat(book.getDefaultAddressId()).isEqualTo(first.getId());
        assertThat(book.isDefault(second)).isFalse();

        Address third = book.add(details("Chi"), true, T0);

        assertThat(book.getDefaultAddressId()).isEqualTo(third.getId());
        assertThat(book.getAddresses()).containsExactly(first, second, third);
    }

    @Test
    void eleventhAddress_isRefused_andTheBookStaysAsItWas() {
        IntStream.range(0, AddressBook.MAX_ADDRESSES)
                .forEach(i -> book.add(details("A" + i), false, T0));

        assertThatThrownBy(() -> book.add(details("Over"), true, T1))
                .isInstanceOfSatisfying(
                        AddressBookFullException.class,
                        e -> assertThat(e.getCode()).isEqualTo("ADDRESS_BOOK_FULL"));
        assertThat(book.getAddresses()).hasSize(10);
        assertThat(book.getUpdatedAt()).isEqualTo(T0);
    }

    @Test
    void edit_replacesTheContent_andCanMoveTheDefault() {
        Address first = book.add(details("An"), false, T0);
        Address second = book.add(details("Binh"), false, T0);

        book.edit(second.getId(), details("Binh Moi"), false, T1);
        assertThat(second.getDetails().fullName()).isEqualTo("Binh Moi");
        assertThat(book.getDefaultAddressId()).isEqualTo(first.getId());
        assertThat(book.getUpdatedAt()).isEqualTo(T1);

        book.edit(second.getId(), details("Binh Moi"), true, T1);
        assertThat(book.getDefaultAddressId()).isEqualTo(second.getId());
    }

    @Test
    void edit_withoutMakeDefault_doesNotUnsetTheDefault() {
        Address only = book.add(details("An"), true, T0);

        book.edit(only.getId(), details("An"), false, T1);

        assertThat(book.getDefaultAddressId()).isEqualTo(only.getId());
    }

    @Test
    void removingTheDefault_passesItToTheOldestRemaining() {
        Address first = book.add(details("An"), false, T0);
        Address second = book.add(details("Binh"), false, T0);
        Address third = book.add(details("Chi"), false, T0);

        book.remove(first.getId(), T1);

        assertThat(book.getAddresses()).containsExactly(second, third);
        assertThat(book.getDefaultAddressId()).isEqualTo(second.getId());
        assertThat(book.getUpdatedAt()).isEqualTo(T1);
    }

    @Test
    void removingAnotherAddress_keepsTheDefault() {
        Address first = book.add(details("An"), false, T0);
        Address second = book.add(details("Binh"), false, T0);

        book.remove(second.getId(), T1);

        assertThat(book.getDefaultAddressId()).isEqualTo(first.getId());
    }

    @Test
    void removingTheLastAddress_leavesNoDefault() {
        Address only = book.add(details("An"), false, T0);

        book.remove(only.getId(), T1);

        assertThat(book.getAddresses()).isEmpty();
        assertThat(book.getDefaultAddressId()).isNull();
    }

    @Test
    void unknownAddress_isNotFound_andNothingChanges() {
        book.add(details("An"), false, T0);
        UUID stranger = UUID.randomUUID();

        assertThatThrownBy(() -> book.edit(stranger, details("X"), true, T1))
                .isInstanceOfSatisfying(
                        AddressNotFoundException.class,
                        e -> assertThat(e.getCode()).isEqualTo("ADDRESS_NOT_FOUND"));
        assertThatThrownBy(() -> book.remove(stranger, T1))
                .isInstanceOf(AddressNotFoundException.class);
        assertThat(book.getAddresses()).hasSize(1);
        assertThat(book.getUpdatedAt()).isEqualTo(T0);
    }

    @Test
    void addresses_cannotBeChangedFromOutside() {
        book.add(details("An"), false, T0);

        assertThatThrownBy(() -> book.getAddresses().clear())
                .isInstanceOf(UnsupportedOperationException.class);
    }

    static AddressDetails details(String name) {
        return new AddressDetails(name, "0901234567", "1 Le Loi", "", "Ben Nghe", "Quan 1", "HCM");
    }
}
