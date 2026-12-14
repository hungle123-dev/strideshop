package com.strideshop.identity.application.port.driven;

import com.strideshop.identity.domain.model.RawPassword;

public interface CommonPasswordsPort {

    boolean contains(RawPassword password);
}
