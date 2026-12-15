package com.strideshop.customer.application.dto;

import java.util.ArrayList;
import java.util.List;

import com.strideshop.customer.domain.model.Address;
import com.strideshop.customer.domain.model.AddressBook;

/**
 * Sổ địa chỉ trả ra ngoài: địa chỉ mặc định đứng đầu (checkout điền sẵn địa chỉ này), sau đó theo
 * thứ tự thêm vào.
 *
 * @param maxAddresses giới hạn của sổ, để frontend không chép hằng số
 */
public record AddressBookView(List<AddressView> addresses, int maxAddresses) {

    public static AddressBookView empty() {
        return new AddressBookView(List.of(), AddressBook.MAX_ADDRESSES);
    }

    public static AddressBookView of(AddressBook book) {
        List<AddressView> views = new ArrayList<>();
        for (Address address : book.getAddresses()) {
            if (book.isDefault(address)) {
                views.addFirst(AddressView.of(address, true));
            } else {
                views.add(AddressView.of(address, false));
            }
        }
        return new AddressBookView(List.copyOf(views), AddressBook.MAX_ADDRESSES);
    }
}
