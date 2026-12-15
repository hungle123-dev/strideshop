package com.strideshop.payment.application.service;

import java.util.List;
import java.util.UUID;

import org.springframework.stereotype.Service;

import com.strideshop.payment.application.port.driven.PendingRefundsPort;
import com.strideshop.payment.application.port.driving.RefundPaymentUseCase;
import com.strideshop.payment.application.port.driving.RetryPendingRefundsUseCase;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Một lượt của job hoàn tiền (M4 plan D-8). Không mở transaction: mỗi khoản gọi cổng riêng. Một
 * khoản lỗi không chặn các khoản sau; nó còn nợ nên lượt sau gặp lại.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class RetryPendingRefundsService implements RetryPendingRefundsUseCase {

    private final PendingRefundsPort pendingRefunds;
    private final RefundPaymentUseCase refundPayment;

    @Override
    public RefundRun retryPending(int limit) {
        List<UUID> orderIds = pendingRefunds.pendingRefundOrderIds(limit);
        int refunded = 0;
        int failed = 0;
        for (UUID orderId : orderIds) {
            try {
                refundPayment.refund(orderId);
                refunded++;
            } catch (RuntimeException e) {
                failed++;
                log.warn("payment.refund.retry.failed orderId={}", orderId, e);
            }
        }
        RefundRun run = new RefundRun(refunded, failed);
        if (!orderIds.isEmpty()) {
            log.info("payment.refund.retry.run pending={} result={}", orderIds.size(), run);
        }
        return run;
    }
}
