package com.strideshop.common.web.idempotency;

import com.strideshop.common.domain.error.ResourceConflictException;

/** Request đầu tiên với key này chưa xong; client đợi rồi gửi lại cùng key. */
public class RequestInProgressException extends ResourceConflictException {

    public RequestInProgressException() {
        super(
                "REQUEST_IN_PROGRESS",
                "A request with this Idempotency-Key is still being processed; retry shortly");
    }
}
