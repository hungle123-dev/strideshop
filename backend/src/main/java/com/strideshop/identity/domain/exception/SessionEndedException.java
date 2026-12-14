package com.strideshop.identity.domain.exception;

import com.strideshop.common.domain.error.UnauthenticatedException;

/**
 * Không còn phiên để đổi token: hết hạn, đã đăng xuất, hoặc bị hủy vì token bị dùng lại. Một mã
 * chung cho mọi lý do: kẻ trộm không cần biết mình bị phát hiện.
 */
public class SessionEndedException extends UnauthenticatedException {

    public SessionEndedException() {
        super("SESSION_ENDED", "The session has ended, please sign in again");
    }
}
