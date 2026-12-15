package com.strideshop.customer.domain.exception;

import java.util.UUID;

import com.strideshop.common.domain.error.ResourceNotFoundException;

/** Không có trong sổ của người gọi; địa chỉ của người khác cũng là 404 như không có. */
public class AddressNotFoundException extends ResourceNotFoundException {

    public AddressNotFoundException(UUID addressId) {
        super("ADDRESS_NOT_FOUND", "Address " + addressId + " is not in the address book");
    }
}
