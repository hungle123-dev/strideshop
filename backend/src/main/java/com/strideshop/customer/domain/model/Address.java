package com.strideshop.customer.domain.model;

import java.time.Instant;
import java.util.UUID;

import com.strideshop.common.domain.model.Entity;
import com.strideshop.common.domain.util.Preconditions;

import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** Một địa chỉ trong {@link AddressBook}; chỉ đổi được qua sổ, để sổ giữ được bất biến. */
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Address extends Entity<UUID> {

    private UUID id;
    private AddressDetails details;
    private Instant createdAt;

    @Builder
    private static Address rehydrate(UUID id, AddressDetails details, Instant createdAt) {
        Address address = new Address();
        address.id = id;
        address.details = details;
        address.createdAt = createdAt;
        return address;
    }

    static Address create(AddressDetails details, Instant now) {
        Preconditions.requireNonNull(details, "details");
        Preconditions.requireNonNull(now, "now");
        return Address.builder().id(UUID.randomUUID()).details(details).createdAt(now).build();
    }

    void replace(AddressDetails details) {
        this.details = Preconditions.requireNonNull(details, "details");
    }
}
