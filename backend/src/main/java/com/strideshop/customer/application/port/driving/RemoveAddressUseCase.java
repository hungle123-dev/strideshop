package com.strideshop.customer.application.port.driving;

import com.strideshop.customer.application.dto.AddressBookView;
import com.strideshop.customer.application.dto.RemoveAddressCommand;

/**
 * Xoá một địa chỉ; xoá địa chỉ mặc định thì địa chỉ cũ nhất còn lại thành mặc định. Trả cả sổ sau
 * khi đổi.
 */
public interface RemoveAddressUseCase {

    AddressBookView execute(RemoveAddressCommand command);
}
