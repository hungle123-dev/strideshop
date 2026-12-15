package com.strideshop.customer.infrastructure.persistence.entity;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import org.hibernate.annotations.CreationTimestamp;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** Bảng {@code customer.address_book}; các địa chỉ ở {@code customer.address}. */
@Entity
@Table(name = "address_book", schema = "customer")
@Getter
@Setter
@NoArgsConstructor
public class AddressBookJpaEntity {

    @Id
    @Column(name = "account_id")
    private UUID accountId;

    @Version private Long version;

    @Column(name = "default_address_id")
    private UUID defaultAddressId;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @OneToMany(cascade = CascadeType.ALL, orphanRemoval = true)
    @JoinColumn(name = "account_id", nullable = false, updatable = false)
    @OrderBy("createdAt ASC, id ASC")
    private List<AddressJpaEntity> addresses = new ArrayList<>();
}
