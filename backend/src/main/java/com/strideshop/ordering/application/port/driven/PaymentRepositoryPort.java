package com.strideshop.ordering.application.port.driven;

import java.util.Optional;
import java.util.UUID;

import com.strideshop.ordering.domain.model.Payment;

public interface PaymentRepositoryPort {

    Payment save(Payment payment);

    Optional<Payment> findByOrderId(UUID orderId);

    /** Theo id PaymentIntent ở cổng: webhook chỉ biết id này (ORD-06). */
    Optional<Payment> findByProviderRef(String providerRef);
}
