package com.strideshop.ordering.application.service;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.springframework.stereotype.Service;

import com.strideshop.inventory.application.port.driving.DeferOverdueHoldUseCase;
import com.strideshop.inventory.application.port.driving.FindOverdueHoldsUseCase;
import com.strideshop.ordering.application.port.driven.OrderRepositoryPort;
import com.strideshop.ordering.application.port.driving.ExpireOverdueOrdersUseCase;
import com.strideshop.ordering.domain.model.Order;
import com.strideshop.ordering.domain.model.OrderStatus;
import com.strideshop.payment.application.port.driving.SettlePaymentUseCase;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Job hết hạn (ORD-07). Không mở transaction: với mỗi đơn quá hạn, nhờ module payment chốt tiền
 * (gọi cổng, ngoài transaction), rồi mới đóng đơn trong một transaction ngắn. Lượt giữ hàng ở
 * {@code inventory}, tiền ở {@code payment}, nhưng quyết định hết hạn ở {@code ordering} vì đó là
 * số phận của đơn (BD-10).
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ExpireOverdueOrdersService implements ExpireOverdueOrdersUseCase {

    /**
     * Đơn chưa đóng được (tiền chưa ngã ngũ, cổng lỗi, lỗi khác) thì lượt giữ của nó được hoãn
     * chừng này rồi mới vào lô lại: lô 50 không bị lấp mãi bởi cùng những đơn đó.
     */
    static final Duration RECHECK_AFTER = Duration.ofMinutes(5);

    private final FindOverdueHoldsUseCase overdueHolds;
    private final DeferOverdueHoldUseCase deferHold;
    private final OrderRepositoryPort orders;
    private final SettlePaymentUseCase settlePayment;
    private final PendingOrderCloser closer;
    private final Clock clock;

    @Override
    public ExpiryRun expireOverdue(Instant now, int limit) {
        // đo bằng đồng hồ thật, không bằng `now`: `now` là mốc so hạn giữ hàng, test đặt tùy ý
        Instant stopBy = Instant.now(clock).plus(WORK_BUDGET);
        List<UUID> orderIds = overdueHolds.overdueOrderIds(now, limit);
        int expired = 0;
        int paid = 0;
        int postponed = 0;
        int failed = 0;
        for (UUID orderId : orderIds) {
            if (!Instant.now(clock).isBefore(stopBy)) {
                // Mỗi đơn có thể gọi cổng một lần (TD-15): dừng trước khi job mất khóa. Đơn còn
                // lại vẫn quá hạn, lượt sau làm tiếp.
                log.warn(
                        "order.expiry.stopped overdue={} done={}: out of time, next run goes on",
                        orderIds.size(),
                        expired + paid + postponed + failed);
                break;
            }
            try {
                switch (expireOne(orderId, now)) {
                    case EXPIRED -> expired++;
                    case PAID -> paid++;
                    case POSTPONED -> {
                        postponed++;
                        deferHold.defer(orderId, now.plus(RECHECK_AFTER));
                    }
                    case SKIPPED -> {
                        // đơn vừa kết thúc giữa lúc đọc lô và lúc đọc đơn: việc đã có người làm
                    }
                }
            } catch (RuntimeException e) {
                // Một đơn lỗi không được chặn cả lô; lượt giữ vẫn ACTIVE, lần sau (sau khi hoãn)
                // gặp lại.
                failed++;
                log.warn("order.expiry.failed orderId={}", orderId, e);
                deferQuietly(orderId, now);
            }
        }
        ExpiryRun run = new ExpiryRun(expired, paid, postponed, failed);
        if (!orderIds.isEmpty()) {
            log.info("order.expiry.run overdue={} result={}", orderIds.size(), run);
        }
        return run;
    }

    private enum Result {
        EXPIRED,
        PAID,
        POSTPONED,
        SKIPPED
    }

    private void deferQuietly(UUID orderId, Instant now) {
        try {
            deferHold.defer(orderId, now.plus(RECHECK_AFTER));
        } catch (RuntimeException e) {
            log.warn("order.expiry.defer.failed orderId={}", orderId, e);
        }
    }

    private Result expireOne(UUID orderId, Instant now) {
        Order order =
                orders.findById(orderId)
                        .orElseThrow(() -> new IllegalStateException("No order " + orderId));
        if (order.getStatus() != OrderStatus.PENDING_PAYMENT) {
            // Thường là cuộc đua bình thường: webhook vừa ghi PAID, hoặc đơn vừa bị thay, sau lúc
            // đọc lô. Lượt giữ khi đó đã trừ kho / đã nhả, nên hoãn không trúng dòng nào. Còn
            // trúng (lượt giữ vẫn ACTIVE) thì đơn kết thúc mà hàng vẫn bị giữ: dữ liệu lệch.
            if (!deferHold.defer(orderId, now.plus(RECHECK_AFTER))) {
                log.info(
                        "order.expiry.skipped number={} status={}",
                        order.getNumber(),
                        order.getStatus());
                return Result.SKIPPED;
            }
            throw new IllegalStateException(
                    "Order "
                            + order.getNumber()
                            + " is "
                            + order.getStatus()
                            + " but still holds stock");
        }
        return switch (settlePayment.settle(orderId)) {
            case PAID -> Result.PAID;
            case UNDECIDED -> Result.POSTPONED;
            case CLOSABLE -> closer.expire(orderId, now) ? Result.EXPIRED : Result.POSTPONED;
        };
    }
}
