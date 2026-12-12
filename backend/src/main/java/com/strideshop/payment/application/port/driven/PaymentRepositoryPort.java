package com.strideshop.payment.application.port.driven;

import java.util.Optional;
import java.util.UUID;

import com.strideshop.payment.domain.model.Payment;

public interface PaymentRepositoryPort {

    Payment save(Payment payment);

    Optional<Payment> findByOrderId(UUID orderId);

    /** Thanh toán có lần thử {@code providerRef}: webhook chỉ biết id ở cổng. */
    Optional<Payment> findByProviderRef(String providerRef);
}
