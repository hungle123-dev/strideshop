package com.strideshop.customer.domain.model;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import com.strideshop.common.domain.model.AggregateRoot;
import com.strideshop.common.domain.util.Preconditions;
import com.strideshop.customer.domain.exception.AddressBookFullException;
import com.strideshop.customer.domain.exception.AddressNotFoundException;

import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * Sổ địa chỉ của một tài khoản (FR-ACC-05). Mỗi tài khoản một sổ, id của sổ là id tài khoản bên
 * {@code identity} (chỉ biết id, M4 plan D-1).
 *
 * <p>Bất biến: tối đa {@link #MAX_ADDRESSES} địa chỉ; sổ có địa chỉ thì có <b>đúng một</b> địa chỉ
 * mặc định, sổ trống thì không có. Mặc định là một id trên sổ chứ không phải cờ trên từng địa chỉ,
 * nên "hai địa chỉ mặc định" không biểu diễn được. Thao tác lỗi không làm đổi sổ.
 */
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class AddressBook extends AggregateRoot<UUID> {

    public static final int MAX_ADDRESSES = 10;

    private UUID accountId;

    /** Theo thứ tự thêm vào. */
    private List<Address> addresses = new ArrayList<>();

    /** {@code null} khi và chỉ khi sổ trống. */
    private UUID defaultAddressId;

    private Instant updatedAt;

    @Builder
    private static AddressBook rehydrate(
            UUID accountId, List<Address> addresses, UUID defaultAddressId, Instant updatedAt) {
        AddressBook book = new AddressBook();
        book.accountId = accountId;
        if (addresses != null) {
            book.addresses.addAll(addresses);
        }
        book.defaultAddressId = defaultAddressId;
        book.updatedAt = updatedAt;
        return book;
    }

    public static AddressBook open(UUID accountId, Instant now) {
        Preconditions.requireNonNull(accountId, "accountId");
        Preconditions.requireNonNull(now, "now");
        return AddressBook.builder().accountId(accountId).updatedAt(now).build();
    }

    @Override
    public UUID getId() {
        return accountId;
    }

    public List<Address> getAddresses() {
        return List.copyOf(addresses);
    }

    public boolean isDefault(Address address) {
        return address.getId().equals(defaultAddressId);
    }

    /**
     * Địa chỉ đầu tiên của sổ luôn thành mặc định, dù {@code makeDefault} là gì: sổ có địa chỉ thì
     * phải có mặc định.
     */
    public Address add(AddressDetails details, boolean makeDefault, Instant now) {
        Preconditions.requireNonNull(now, "now");
        if (addresses.size() >= MAX_ADDRESSES) {
            throw new AddressBookFullException(MAX_ADDRESSES);
        }
        Address address = Address.create(details, now);
        addresses.add(address);
        if (makeDefault || defaultAddressId == null) {
            defaultAddressId = address.getId();
        }
        updatedAt = now;
        return address;
    }

    /**
     * Sửa nội dung, và đặt làm mặc định nếu {@code makeDefault}. {@code makeDefault = false} trên
     * địa chỉ đang mặc định không bỏ được mặc định: muốn đổi thì đặt địa chỉ khác làm mặc định.
     */
    public void edit(UUID addressId, AddressDetails details, boolean makeDefault, Instant now) {
        Preconditions.requireNonNull(now, "now");
        Address address = find(addressId);
        address.replace(details);
        if (makeDefault) {
            defaultAddressId = address.getId();
        }
        updatedAt = now;
    }

    /** Xoá địa chỉ mặc định thì địa chỉ cũ nhất còn lại thành mặc định. */
    public void remove(UUID addressId, Instant now) {
        Preconditions.requireNonNull(now, "now");
        Address address = find(addressId);
        addresses.remove(address);
        if (address.getId().equals(defaultAddressId)) {
            defaultAddressId = addresses.isEmpty() ? null : addresses.getFirst().getId();
        }
        updatedAt = now;
    }

    private Address find(UUID addressId) {
        return addresses.stream()
                .filter(address -> address.getId().equals(addressId))
                .findFirst()
                .orElseThrow(() -> new AddressNotFoundException(addressId));
    }
}
