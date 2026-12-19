package com.strideshop.payment.application.service;

import java.util.List;
import java.util.UUID;
import java.util.function.BooleanSupplier;

import org.springframework.stereotype.Service;

import com.strideshop.payment.application.port.driven.LateRefundsPort;
import com.strideshop.payment.application.port.driven.PendingRefundsPort;
import com.strideshop.payment.application.port.driving.RefundPaymentUseCase;
import com.strideshop.payment.application.port.driving.RetryPendingRefundsUseCase;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Một lượt của job hoàn tiền (M4 plan D-8): nợ hoàn của đơn đã hủy, rồi nợ hoàn tiền về muộn
 * (REV-08). Không mở transaction: mỗi khoản gọi cổng riêng. Khoản hoàn cổng còn đang xử lý cũng còn
 * nợ: lượt sau hỏi lại tới khi cổng báo xong.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class RetryPendingRefundsService implements RetryPendingRefundsUseCase {

    private final PendingRefundsPort pendingRefunds;
    private final LateRefundsPort lateRefunds;
    private final RefundPaymentUseCase refundPayment;
    private final LatePaymentRefunder lateRefunder;

    @Override
    public RefundRun retryPending(int limit) {
        Tally tally = new Tally();
        List<UUID> orderIds = pendingRefunds.pendingRefundOrderIds(limit);
        for (UUID orderId : orderIds) {
            tally.add(() -> refundPayment.refund(orderId), "orderId=" + orderId);
        }
        List<String> lateRefs = lateRefunds.owed(limit);
        for (String ref : lateRefs) {
            tally.add(() -> lateRefunder.refund(ref), "ref=" + ref);
        }
        RefundRun run = new RefundRun(tally.refunded, tally.pending, tally.failed);
        if (!orderIds.isEmpty() || !lateRefs.isEmpty()) {
            log.info(
                    "payment.refund.retry.run cancelled={} late={} result={}",
                    orderIds.size(),
                    lateRefs.size(),
                    run);
        }
        return run;
    }

    /** Một khoản lỗi không chặn các khoản sau; nó còn nợ nên lượt sau gặp lại. */
    private static final class Tally {
        int refunded;
        int pending;
        int failed;

        void add(BooleanSupplier refund, String what) {
            try {
                if (refund.getAsBoolean()) {
                    refunded++;
                } else {
                    pending++;
                }
            } catch (RuntimeException e) {
                failed++;
                log.warn("payment.refund.retry.failed {}", what, e);
            }
        }
    }
}
