package com.strideshop.identity.application.service;

import java.time.Clock;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.strideshop.common.domain.util.SecretTokens;
import com.strideshop.identity.application.port.driven.SessionRepositoryPort;
import com.strideshop.identity.domain.model.RefreshToken;
import com.strideshop.identity.domain.model.Session;
import com.strideshop.identity.domain.model.TokenUse;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Mở, đổi token, kết thúc phiên: mỗi việc một transaction ngắn (AUTH-02). <b>Phần cốt lõi.</b>
 *
 * <p><b>Khóa theo thứ tự token rồi phiên.</b> Hai tab gửi cùng token thì tab sau chờ ở dòng token.
 * Hai token khác nhau của cùng phiên (chủ thật và kẻ trộm) thì gặp nhau ở dòng phiên. Nhờ vậy không
 * thể vừa hủy phiên vừa cấp thêm token cho nó.
 *
 * <p><b>Trả kết quả, không ném lỗi.</b> Khi phát hiện token bị dùng lại, việc hủy phiên phải được
 * commit. Ném lỗi ở đây là rollback luôn việc hủy đó, kẻ trộm vẫn dùng tiếp được. {@link
 * RefreshSessionService} nhận kết quả rồi mới đổi thành lỗi, sau commit.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class SessionLifecycle {

    private final SessionRepositoryPort sessions;
    private final Clock clock;

    /**
     * @param nextToken token gốc để đưa cho trình duyệt; chỉ có khi {@link TokenUse#ACCEPTED}
     */
    public record Exchange(TokenUse use, UUID accountId, String nextToken) {

        private static Exchange refused(TokenUse use) {
            return new Exchange(use, null, null);
        }

        @Override
        public String toString() {
            return "Exchange[" + use + "]";
        }
    }

    /** Đăng nhập thành công: phiên mới và refresh token đầu tiên của nó. */
    @Transactional
    public String open(UUID accountId) {
        Session session = Session.open(accountId, Instant.now(clock));
        sessions.save(session);
        log.info("session.opened account={}", accountId);
        return issueToken(session);
    }

    @Transactional
    public Exchange exchange(String rawToken) {
        Optional<RefreshToken> found = sessions.findTokenForUpdate(SecretTokens.hash(rawToken));
        if (found.isEmpty()) {
            return Exchange.refused(TokenUse.SESSION_ENDED);
        }
        RefreshToken token = found.get();
        Session session = sessions.findForUpdate(token.getSessionId()).orElseThrow();

        TokenUse use = session.use(token, Instant.now(clock));
        switch (use) {
            case ACCEPTED -> {
                sessions.save(token);
                sessions.save(session);
                return new Exchange(use, session.getAccountId(), issueToken(session));
            }
            case REUSED -> {
                sessions.save(session);
                log.warn(
                        "session.token-reused account={} session={}: session revoked",
                        session.getAccountId(),
                        session.getId());
            }
            case RACED, SESSION_ENDED -> {
                // không có gì đổi
            }
        }
        return Exchange.refused(use);
    }

    /** Đăng xuất. Token cũ của phiên cũng kết thúc được phiên: ai giữ nó thì cứ cho kết thúc. */
    @Transactional
    public void end(String rawToken) {
        sessions.findTokenForUpdate(SecretTokens.hash(rawToken))
                .flatMap(token -> sessions.findForUpdate(token.getSessionId()))
                .ifPresent(
                        session -> {
                            session.revoke(Instant.now(clock));
                            sessions.save(session);
                            log.info("session.ended account={}", session.getAccountId());
                        });
    }

    private String issueToken(Session session) {
        String raw = SecretTokens.newToken();
        sessions.save(session.issueToken(SecretTokens.hash(raw)));
        return raw;
    }
}
