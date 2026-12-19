package com.strideshop.payment.application.service;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.IntConsumer;

import org.springframework.stereotype.Service;

import com.strideshop.payment.application.port.driven.LateRefundsPort;
import com.strideshop.payment.application.port.driven.PendingRefundsPort;
import com.strideshop.payment.application.port.driving.RefundPaymentUseCase;
import com.strideshop.payment.application.port.driving.RetryPendingRefundsUseCase;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Một lượt của job hoàn tiền (M4 plan D-8): nợ hoàn của đơn đã hủy, rồi nợ hoàn tiền về muộn
 * (REV-08). Không mở transaction: mỗi khoản gọi cổng riêng.
 *
 * <p>PAY-01 (TD-23): khoản chưa hoàn xong (cổng lỗi, cổng còn đang xử lý, hay đã bỏ cuộc sau 3 lần
 * hoàn hỏng) được hẹn lượt sau theo {@link #BACKOFF}, không hỏi lại mỗi phút. Khoản hỏng mãi vì thế
 * không nằm đầu lô mãi, khoản phía sau tới lượt. Tới bậc cuối thì mỗi ngày thử một lần và ghi log
 * lỗi để người xem: tiền khách đang kẹt.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class RetryPendingRefundsService implements RetryPendingRefundsUseCase {

    /** Chờ sau lần chưa xong thứ 1, 2, …; từ lần thứ 6 trở đi là bậc cuối. */
    static final List<Duration> BACKOFF =
            List.of(
                    Duration.ofMinutes(1),
                    Duration.ofMinutes(5),
                    Duration.ofMinutes(30),
                    Duration.ofHours(2),
                    Duration.ofHours(6),
                    Duration.ofHours(24));

    private final PendingRefundsPort pendingRefunds;
    private final LateRefundsPort lateRefunds;
    private final RefundPaymentUseCase refundPayment;
    private final LatePaymentRefunder lateRefunder;
    private final Clock clock;

    @Override
    public RefundRun retryPending(int limit) {
        Instant start = Instant.now(clock);
        Instant stopBy = start.plus(WORK_BUDGET);
        Tally tally = new Tally();
        List<PendingRefundsPort.Due> owed = pendingRefunds.due(start, limit);
        List<LateRefundsPort.Due> late = lateRefunds.due(start, limit);
        for (PendingRefundsPort.Due due : owed) {
            if (timeIsUp(stopBy)) {
                return tally.stopped();
            }
            tally.add(
                    () -> refundPayment.refund(due.orderId()),
                    due.failures(),
                    failures ->
                            pendingRefunds.retryLater(due.orderId(), failures, retryAt(failures)),
                    "orderId=" + due.orderId());
        }
        for (LateRefundsPort.Due due : late) {
            if (timeIsUp(stopBy)) {
                return tally.stopped();
            }
            tally.add(
                    () -> lateRefunder.refund(due.providerRef()),
                    due.failures(),
                    failures ->
                            lateRefunds.retryLater(due.providerRef(), failures, retryAt(failures)),
                    "ref=" + due.providerRef());
        }
        RefundRun run = tally.run();
        if (!owed.isEmpty() || !late.isEmpty()) {
            log.info(
                    "payment.refund.retry.run cancelled={} late={} result={}",
                    owed.size(),
                    late.size(),
                    run);
        }
        return run;
    }

    /** Hết giờ thì dừng trước khi job mất khóa; phần còn lại vẫn tới hạn, lượt sau làm (TD-15). */
    private boolean timeIsUp(Instant stopBy) {
        return !Instant.now(clock).isBefore(stopBy);
    }

    private Instant retryAt(int failures) {
        return Instant.now(clock).plus(backoff(failures));
    }

    static Duration backoff(int failures) {
        return BACKOFF.get(Math.min(failures, BACKOFF.size()) - 1);
    }

    /** Một khoản lỗi không chặn các khoản sau; khoản chưa xong được hẹn lượt sau. */
    private final class Tally {
        int refunded;
        int pending;
        int failed;

        void add(BooleanSupplier refund, int failuresBefore, IntConsumer retryLater, String what) {
            boolean done;
            try {
                done = refund.getAsBoolean();
                if (!done) {
                    pending++;
                }
            } catch (RuntimeException e) {
                done = false;
                failed++;
                log.warn("payment.refund.retry.failed {}", what, e);
            }
            if (done) {
                refunded++;
                return;
            }
            int failures = failuresBefore + 1;
            if (failures >= BACKOFF.size()) {
                log.error(
                        "payment.refund.stuck {} failures={}: retried once a day, look at it",
                        what,
                        failures);
            }
            try {
                retryLater.accept(failures);
            } catch (RuntimeException e) {
                // không hẹn được thì lượt sau gặp lại ngay: chỉ mất phần lùi, không mất khoản nợ
                log.warn("payment.refund.retry.postpone-failed {}", what, e);
            }
        }

        RefundRun run() {
            return new RefundRun(refunded, pending, failed);
        }

        RefundRun stopped() {
            log.warn(
                    "payment.refund.retry.stopped result={}: out of time, next run goes on", run());
            return run();
        }
    }
}
