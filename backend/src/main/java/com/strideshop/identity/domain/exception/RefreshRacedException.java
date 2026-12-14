package com.strideshop.identity.domain.exception;

import com.strideshop.common.domain.error.ResourceConflictException;

/** Một tab khác vừa đổi token này xong (M4 plan D-4): gửi lại là dùng cookie mới. */
public class RefreshRacedException extends ResourceConflictException {

    public RefreshRacedException() {
        super("REFRESH_RACED", "The session was refreshed a moment ago, please try again");
    }
}
