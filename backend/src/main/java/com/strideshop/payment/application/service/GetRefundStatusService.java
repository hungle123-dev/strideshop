package com.strideshop.payment.application.service;

import java.util.UUID;

import org.springframework.stereotype.Service;

import com.strideshop.payment.application.dto.RefundStatus;
import com.strideshop.payment.application.port.driven.PaymentRepositoryPort;
import com.strideshop.payment.application.port.driving.GetRefundStatusUseCase;
import com.strideshop.payment.domain.model.Payment;
import com.strideshop.payment.domain.model.PaymentStatus;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class GetRefundStatusService implements GetRefundStatusUseCase {

    private final PaymentRepositoryPort payments;

    @Override
    public RefundStatus refundStatus(UUID orderId) {
        return payments.findByOrderId(orderId)
                .map(GetRefundStatusService::statusOf)
                .orElse(RefundStatus.NONE);
    }

    private static RefundStatus statusOf(Payment payment) {
        if (payment.isRefundPending()) {
            return RefundStatus.PENDING;
        }
        return payment.getStatus() == PaymentStatus.REFUNDED
                ? RefundStatus.REFUNDED
                : RefundStatus.NONE;
    }
}
