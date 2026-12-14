package com.strideshop.identity.domain.model;

import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

import com.strideshop.common.domain.model.AggregateRoot;
import com.strideshop.common.domain.util.Preconditions;

import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * Một lần đăng nhập trên một trình duyệt (FR-ACC-02). Phiên có một chuỗi refresh token nối tiếp
 * nhau, mỗi lúc chỉ token mới nhất dùng được. <b>{@link #use} là toàn bộ luật xoay vòng.</b>
 */
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Session extends AggregateRoot<UUID> {

    /** Không quay lại trong chừng này thì phải đăng nhập lại; mỗi lần đổi token tính lại từ đầu. */
    public static final Duration LIFETIME = Duration.ofDays(7);

    /**
     * Hai tab cùng đổi một token cách nhau vài phần trăm giây; kẻ trộm thường dùng nó sau nhiều
     * phút. 10 giây đủ dài cho mạng chậm, đủ ngắn để không che cho kẻ trộm (M4 plan D-4).
     */
    static final Duration RACE_WINDOW = Duration.ofSeconds(10);

    private UUID id;
    private UUID accountId;
    private Instant expiresAt;

    /** Đăng xuất, hoặc phát hiện token bị dùng lại; {@code null} khi chưa. */
    private Instant revokedAt;

    @Builder
    private static Session rehydrate(
            UUID id, UUID accountId, Instant expiresAt, Instant revokedAt) {
        Session session = new Session();
        session.id = id;
        session.accountId = accountId;
        session.expiresAt = expiresAt;
        session.revokedAt = revokedAt;
        return session;
    }

    public static Session open(UUID accountId, Instant now) {
        Preconditions.requireNonNull(accountId, "accountId");
        return Session.builder()
                .id(UUID.randomUUID())
                .accountId(accountId)
                .expiresAt(now.plus(LIFETIME))
                .build();
    }

    /** Token kế tiếp của phiên; bên gọi sinh token ngẫu nhiên và chỉ đưa bản băm vào đây. */
    public RefreshToken issueToken(String hash) {
        return RefreshToken.unused(hash, id);
    }

    /**
     * Có người đưa {@code token} ra đổi. Thứ tự kiểm quan trọng:
     *
     * <ol>
     *   <li>Phiên đã kết thúc → không token nào còn giá trị.
     *   <li>Token chưa dùng → hợp lệ: đánh dấu đã dùng, gia hạn phiên.
     *   <li>Vừa dùng chưa tới {@link #RACE_WINDOW} → hai tab đua nhau. Không cấp gì, không hủy gì:
     *       nếu đây là kẻ trộm thì nó cũng không nhận được token nào.
     *   <li>Còn lại → token bị chép. Không biết ai là chủ thật, nên hủy cả phiên.
     * </ol>
     */
    public TokenUse use(RefreshToken token, Instant now) {
        if (!id.equals(token.getSessionId())) {
            throw new IllegalArgumentException("The token belongs to another session");
        }
        if (!isActive(now)) {
            return TokenUse.SESSION_ENDED;
        }
        if (!token.isUsed()) {
            token.markUsed(now);
            expiresAt = now.plus(LIFETIME);
            return TokenUse.ACCEPTED;
        }
        if (token.usedWithin(RACE_WINDOW, now)) {
            return TokenUse.RACED;
        }
        revoke(now);
        return TokenUse.REUSED;
    }

    public boolean isActive(Instant now) {
        return revokedAt == null && now.isBefore(expiresAt);
    }

    /** Đăng xuất. Gọi lại thì giữ nguyên lần đầu. */
    public void revoke(Instant now) {
        if (revokedAt == null) {
            revokedAt = now;
        }
    }
}
