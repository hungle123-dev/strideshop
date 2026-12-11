package com.strideshop.ordering.domain.exception;

import java.time.Duration;

import com.strideshop.common.domain.error.ResourceConflictException;

public class ReturnWindowExpiredException extends ResourceConflictException {

    public ReturnWindowExpiredException(Duration window) {
        super(
                "RETURN_WINDOW_EXPIRED",
                "Returns are accepted within " + window.toDays() + " days of delivery");
    }
}
