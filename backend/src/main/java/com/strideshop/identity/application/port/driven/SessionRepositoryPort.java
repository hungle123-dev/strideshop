package com.strideshop.identity.application.port.driven;

import java.util.Optional;
import java.util.UUID;

import com.strideshop.identity.domain.model.RefreshToken;
import com.strideshop.identity.domain.model.Session;

/**
 * Hai hàm {@code …ForUpdate} <b>khóa dòng</b> tới hết transaction: hai request dùng cùng một token
 * phải xếp hàng, request sau thấy đúng những gì request trước vừa ghi.
 */
public interface SessionRepositoryPort {

    void save(Session session);

    void save(RefreshToken token);

    Optional<RefreshToken> findTokenForUpdate(String hash);

    Optional<Session> findForUpdate(UUID sessionId);
}
