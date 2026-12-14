package com.strideshop.identity.domain.exception;

import com.strideshop.common.domain.error.ResourceConflictException;

/**
 * Email đã có tài khoản (M4 plan D-13). Message không nhắc lại email: nó đi vào response và log.
 */
public class EmailTakenException extends ResourceConflictException {

    public EmailTakenException() {
        super("EMAIL_TAKEN", "An account with this email already exists");
    }
}
