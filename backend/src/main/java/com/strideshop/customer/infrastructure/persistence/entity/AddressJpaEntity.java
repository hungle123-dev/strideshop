package com.strideshop.customer.infrastructure.persistence.entity;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** Một dòng {@code customer.address}; {@code account_id} do {@link AddressBookJpaEntity} ghi. */
@Entity
@Table(name = "address", schema = "customer")
@Getter
@Setter
@NoArgsConstructor
public class AddressJpaEntity {

    @Id private UUID id;

    @Column(name = "full_name", nullable = false)
    private String fullName;

    @Column(name = "phone", nullable = false)
    private String phone;

    @Column(name = "line1", nullable = false)
    private String line1;

    @Column(name = "line2", nullable = false)
    private String line2;

    @Column(name = "ward", nullable = false)
    private String ward;

    @Column(name = "district", nullable = false)
    private String district;

    @Column(name = "province", nullable = false)
    private String province;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;
}
