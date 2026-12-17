package com.strideshop.ordering.application.service;

import org.springframework.stereotype.Component;

import com.strideshop.ordering.domain.model.Order;
import com.strideshop.payment.application.dto.RefundStatus;
import com.strideshop.payment.application.port.driving.GetRefundStatusUseCase;
import com.strideshop.payment.application.port.driving.RefundPaymentUseCase;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/** Phần hoàn tiền dùng chung của các use case đơn hàng: nhờ payment hoàn, và hỏi đã hoàn chưa. */
@Slf4j
@Component
@RequiredArgsConstructor
class OrderRefunds {

    private final RefundPaymentUseCase refundPayment;
    private final GetRefundStatusUseCase refunds;

    /**
     * Gọi khi đơn đã huỷ và nợ hoàn tiền <b>đã commit</b> (ADR-0013): giờ mới gọi cổng. Lỗi thì
     * không ném: đơn huỷ rồi, khách thấy "đang hoàn tiền", job thử lại mỗi phút.
     */
    void refundAfterCommit(Order order) {
        try {
            refundPayment.refund(order.getId());
        } catch (RuntimeException e) {
            log.warn(
                    "order.cancel.refund.deferred number={}: the retry job will refund",
                    order.getNumber(),
                    e);
        }
    }

    /** Đơn không nợ khách tiền thì khỏi hỏi payment. */
    RefundStatus statusOf(Order order) {
        return order.isRefundRequired() ? refunds.refundStatus(order.getId()) : RefundStatus.NONE;
    }
}
