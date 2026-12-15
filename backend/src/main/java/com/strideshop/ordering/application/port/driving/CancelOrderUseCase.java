package com.strideshop.ordering.application.port.driving;

import java.util.UUID;

import com.strideshop.ordering.application.dto.OrderDetailView;

/**
 * Member huỷ đơn của mình trước khi đơn được xử lý (ORD-09; FR-ORD-06, ADR-0013): hàng về kho đúng
 * một lần, đơn đã trả thẻ được hoàn tiền đúng một lần.
 */
public interface CancelOrderUseCase {

    /**
     * @param orderNumber mã đơn trên URL, chưa kiểm định dạng
     * @param customerId tài khoản trong access token
     * @return đơn sau khi huỷ; đơn đã trả thì {@code refundStatus} là {@code PENDING} hoặc {@code
     *     REFUNDED}
     * @throws com.strideshop.ordering.domain.exception.OrderNotFoundException không có đơn, hoặc
     *     đơn của người khác
     * @throws com.strideshop.ordering.domain.exception.InvalidOrderTransitionException đơn không
     *     còn huỷ được (đã xử lý, đã huỷ, đã hết hạn)
     * @throws com.strideshop.ordering.domain.exception.PaymentNotSettledException đơn thẻ còn chờ
     *     mà chưa chắc tiền có về không: thử lại sau
     * @throws org.springframework.dao.OptimisticLockingFailureException request khác (huỷ lần nữa,
     *     nhân viên xử lý đơn) ghi đơn cùng lúc và thắng
     */
    OrderDetailView cancel(String orderNumber, UUID customerId);
}
