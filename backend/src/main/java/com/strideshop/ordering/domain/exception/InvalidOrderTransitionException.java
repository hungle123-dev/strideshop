package com.strideshop.ordering.domain.exception;

import com.strideshop.common.domain.error.ResourceConflictException;
import com.strideshop.ordering.domain.model.OrderStatus;

import lombok.Getter;

@Getter
public class InvalidOrderTransitionException extends ResourceConflictException {

    private final OrderStatus from;
    private final OrderStatus to;

    public InvalidOrderTransitionException(OrderStatus from, OrderStatus to) {
        super("ORDER_INVALID_TRANSITION", "Cannot change order status from " + from + " to " + to);
        this.from = from;
        this.to = to;
    }
}
