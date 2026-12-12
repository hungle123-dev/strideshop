package com.strideshop.ordering.application.port.driven;

import com.strideshop.ordering.domain.model.Payment;

public interface PaymentRepositoryPort {

    Payment save(Payment payment);
}
