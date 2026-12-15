package com.strideshop.customer.infrastructure.persistence.repository;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.strideshop.customer.infrastructure.persistence.entity.AddressBookJpaEntity;

public interface AddressBookJpaRepository extends JpaRepository<AddressBookJpaEntity, UUID> {

    /**
     * Tạo sổ trống nếu chưa có. Hai request cùng tạo sổ cho một tài khoản: request sau chờ request
     * trước commit rồi không làm gì, thay vì lỗi trùng khoá.
     */
    @Modifying
    @Query(
            value =
                    "INSERT INTO customer.address_book (account_id, updated_at)"
                            + " VALUES (:accountId, :now) ON CONFLICT (account_id) DO NOTHING",
            nativeQuery = true)
    int insertIfAbsent(@Param("accountId") UUID accountId, @Param("now") Instant now);

    /** Giữ dòng sổ tới hết transaction; chỉ khoá, không đọc lại dữ liệu. */
    @Query(
            value =
                    "SELECT b.account_id FROM customer.address_book b"
                            + " WHERE b.account_id = :accountId FOR UPDATE",
            nativeQuery = true)
    Optional<UUID> lockRow(@Param("accountId") UUID accountId);
}
