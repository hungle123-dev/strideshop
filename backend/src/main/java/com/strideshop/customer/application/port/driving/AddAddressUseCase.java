package com.strideshop.customer.application.port.driving;

import com.strideshop.customer.application.dto.AddAddressCommand;
import com.strideshop.customer.application.dto.AddressBookView;

/** Thêm địa chỉ (FR-ACC-05); sổ đầy thì 409 `ADDRESS_BOOK_FULL`. Trả cả sổ sau khi đổi. */
public interface AddAddressUseCase {

    AddressBookView execute(AddAddressCommand command);
}
