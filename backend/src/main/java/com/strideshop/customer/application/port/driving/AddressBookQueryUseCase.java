package com.strideshop.customer.application.port.driving;

import java.util.UUID;

import com.strideshop.customer.application.dto.AddressBookView;

/** Sổ địa chỉ của tài khoản; chưa lưu địa chỉ nào thì sổ trống. */
public interface AddressBookQueryUseCase {

    AddressBookView get(UUID accountId);
}
