package com.strideshop.payment.infrastructure.persistence.repository;

import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.strideshop.payment.infrastructure.persistence.entity.PaymentJpaEntity;

public interface PaymentJpaRepository extends JpaRepository<PaymentJpaEntity, UUID> {

    Optional<PaymentJpaEntity> findByOrderId(UUID orderId);

    /** Index {@code uk_payment_attempt_ref (provider_ref, provider)} phục vụ lần tìm này. */
    @Query(
            "SELECT p FROM PaymentJpaEntity p JOIN p.attempts a"
                    + " WHERE a.providerRef = :providerRef")
    Optional<PaymentJpaEntity> findByProviderRef(@Param("providerRef") String providerRef);
}
