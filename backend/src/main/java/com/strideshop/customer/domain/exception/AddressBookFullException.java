package com.strideshop.customer.domain.exception;

import com.strideshop.common.domain.error.ResourceConflictException;

/** Sổ đã đủ {@code max} địa chỉ (FR-ACC-05): xoá bớt rồi thêm. */
public class AddressBookFullException extends ResourceConflictException {

    public AddressBookFullException(int max) {
        super("ADDRESS_BOOK_FULL", "The address book already holds " + max + " addresses");
    }
}
