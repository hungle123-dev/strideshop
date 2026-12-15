package com.strideshop.customer.application.port.driving;

import com.strideshop.customer.application.dto.AddressBookView;
import com.strideshop.customer.application.dto.EditAddressCommand;

/** Sửa một địa chỉ, có thể đặt làm mặc định; không có trong sổ thì 404. Trả cả sổ sau khi đổi. */
public interface EditAddressUseCase {

    AddressBookView execute(EditAddressCommand command);
}
