package com.strideshop.identity.domain.model;

import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

import com.strideshop.common.domain.util.Preconditions;

import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * Một refresh token của một phiên: chỉ dùng được một lần. Giữ bản băm, không bao giờ giữ token gốc.
 * Token đã dùng vẫn được lưu lại: nhận ra nó khi quay lại là cách phát hiện bị trộm.
 */
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class RefreshToken {

    private String hash;
    private UUID sessionId;

    /** {@code null}: chưa dùng. */
    private Instant usedAt;

    @Builder
    private static RefreshToken rehydrate(String hash, UUID sessionId, Instant usedAt) {
        RefreshToken token = new RefreshToken();
        token.hash = hash;
        token.sessionId = sessionId;
        token.usedAt = usedAt;
        return token;
    }

    static RefreshToken unused(String hash, UUID sessionId) {
        Preconditions.requireNotBlank(hash, "hash");
        return RefreshToken.builder().hash(hash).sessionId(sessionId).build();
    }

    boolean isUsed() {
        return usedAt != null;
    }

    void markUsed(Instant now) {
        usedAt = now;
    }

    /** Đã dùng, và mới dùng trong vòng {@code window} tính tới {@code now}. */
    boolean usedWithin(Duration window, Instant now) {
        return now.isBefore(usedAt.plus(window));
    }
}
