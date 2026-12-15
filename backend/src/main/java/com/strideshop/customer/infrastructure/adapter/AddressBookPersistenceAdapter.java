package com.strideshop.customer.infrastructure.adapter;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import com.strideshop.customer.application.port.driven.AddressBookRepositoryPort;
import com.strideshop.customer.domain.model.Address;
import com.strideshop.customer.domain.model.AddressBook;
import com.strideshop.customer.domain.model.AddressDetails;
import com.strideshop.customer.infrastructure.persistence.entity.AddressBookJpaEntity;
import com.strideshop.customer.infrastructure.persistence.entity.AddressJpaEntity;
import com.strideshop.customer.infrastructure.persistence.repository.AddressBookJpaRepository;

import lombok.RequiredArgsConstructor;

/** Lưu và dựng lại {@link AddressBook}: tự map entity ↔ domain, không class mapper. */
@Component
@RequiredArgsConstructor
public class AddressBookPersistenceAdapter implements AddressBookRepositoryPort {

    private final AddressBookJpaRepository books;

    @Override
    @Transactional(readOnly = true)
    public Optional<AddressBook> findByAccountId(UUID accountId) {
        return books.findById(accountId).map(this::toDomain);
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public AddressBook lockOrOpen(UUID accountId, Instant now) {
        books.insertIfAbsent(accountId, now);
        books.lockRow(accountId);
        return books.findById(accountId).map(this::toDomain).orElseThrow();
    }

    @Override
    @Transactional
    public AddressBook save(AddressBook book) {
        AddressBookJpaEntity entity =
                books.findById(book.getAccountId()).orElseGet(AddressBookJpaEntity::new);
        entity.setAccountId(book.getAccountId());
        entity.setDefaultAddressId(book.getDefaultAddressId());
        entity.setUpdatedAt(book.getUpdatedAt());
        syncAddresses(book.getAddresses(), entity.getAddresses());
        return toDomain(books.saveAndFlush(entity));
    }

    /**
     * Đồng bộ theo id: địa chỉ còn trên sổ thì ghi đè tại chỗ, mới thì thêm, đã xoá thì bỏ (xoá
     * dòng nhờ {@code orphanRemoval}). Không {@code clear()} rồi thêm lại (docs/15 §4.4).
     */
    private void syncAddresses(List<Address> wanted, List<AddressJpaEntity> rows) {
        Set<UUID> keep = wanted.stream().map(Address::getId).collect(Collectors.toSet());
        rows.removeIf(row -> !keep.contains(row.getId()));
        Map<UUID, AddressJpaEntity> byId =
                rows.stream()
                        .collect(Collectors.toMap(AddressJpaEntity::getId, Function.identity()));
        for (Address address : wanted) {
            AddressJpaEntity row = byId.get(address.getId());
            if (row == null) {
                row = new AddressJpaEntity();
                row.setId(address.getId());
                row.setCreatedAt(address.getCreatedAt());
                rows.add(row);
            }
            AddressDetails d = address.getDetails();
            row.setFullName(d.fullName());
            row.setPhone(d.phone());
            row.setLine1(d.line1());
            row.setLine2(d.line2());
            row.setWard(d.ward());
            row.setDistrict(d.district());
            row.setProvince(d.province());
        }
    }

    private AddressBook toDomain(AddressBookJpaEntity entity) {
        return AddressBook.builder()
                .accountId(entity.getAccountId())
                .defaultAddressId(entity.getDefaultAddressId())
                .updatedAt(entity.getUpdatedAt())
                .addresses(
                        entity.getAddresses().stream()
                                .map(
                                        row ->
                                                Address.builder()
                                                        .id(row.getId())
                                                        .createdAt(row.getCreatedAt())
                                                        .details(
                                                                new AddressDetails(
                                                                        row.getFullName(),
                                                                        row.getPhone(),
                                                                        row.getLine1(),
                                                                        row.getLine2(),
                                                                        row.getWard(),
                                                                        row.getDistrict(),
                                                                        row.getProvince()))
                                                        .build())
                                .toList())
                .build();
    }
}
