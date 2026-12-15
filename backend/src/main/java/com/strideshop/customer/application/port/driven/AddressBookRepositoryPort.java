package com.strideshop.customer.application.port.driven;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import com.strideshop.customer.domain.model.AddressBook;

public interface AddressBookRepositoryPort {

    /** Chỉ đọc, không khoá. Tài khoản chưa từng lưu địa chỉ thì rỗng. */
    Optional<AddressBook> findByAccountId(UUID accountId);

    /**
     * Sổ của tài khoản, <b>khoá</b> tới hết transaction; chưa có thì tạo sổ trống rồi khoá. Mọi lần
     * ghi vào một sổ nhờ vậy chạy lần lượt, nên giới hạn 10 địa chỉ không bị hai request cùng lúc
     * vượt qua. Phải gọi trong transaction.
     */
    AddressBook lockOrOpen(UUID accountId, Instant now);

    AddressBook save(AddressBook book);
}
